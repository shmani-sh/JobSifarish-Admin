package com.jobSifarish.payment.gateway;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cashfree client for the admin service: checks a learner payment before a payout, issues refunds and
 * reads their status. Used for payment rows whose {@code payment_gateway} is CASHFREE.
 *
 * <p>Cashfree works per order: payments and refunds live under {@code /orders/{order_id}}. Our payment row
 * keeps the Cashfree order ID in {@code orderId} and the Cashfree payment ID in {@code transactionId}.
 *
 * <p>Same failure rules as {@link RazorpayGateway}: without keys the service still starts, but every call
 * fails with 503. There is no mock mode. A Cashfree error is reported as an error, never guessed.
 */
@Slf4j
@Component
public class CashfreeAdminGateway {

    public static final String NAME = "CASHFREE";
    static final String SANDBOX_BASE_URL = "https://sandbox.cashfree.com/pg";
    static final String PRODUCTION_BASE_URL = "https://api.cashfree.com/pg";

    /** Refunds that will not move money. Every other state (SUCCESS, PENDING, ONHOLD) counts as refunded money. */
    private static final Set<String> DEAD_REFUND_STATES = Set.of("CANCELLED", "REJECTED", "FAILED");

    private final String appId;
    private final String secretKey;
    private final String environment;
    private final String apiVersion;
    private final Transport transport;

    /** One HTTP exchange with Cashfree. Replaced in tests. */
    public interface Transport {
        Response send(String method, String url, Map<String, String> headers, String body) throws Exception;
    }

    public record Response(int status, String body) {
        boolean ok() {
            return status >= 200 && status < 300;
        }

        JSONObject json() {
            return body == null || !body.trim().startsWith("{") ? new JSONObject() : new JSONObject(body);
        }

        JSONArray jsonArray() {
            return body == null || !body.trim().startsWith("[") ? new JSONArray() : new JSONArray(body);
        }

        String errorMessage() {
            JSONObject json = json();
            String message = json.optString("message", "");
            String code = json.optString("code", "");
            return "HTTP " + status + (code.isBlank() ? "" : " " + code) + (message.isBlank() ? "" : ": " + message);
        }
    }

    @Autowired
    public CashfreeAdminGateway(@Value("${cashfree.app-id:}") String appId,
                                @Value("${cashfree.secret-key:}") String secretKey,
                                @Value("${cashfree.environment:sandbox}") String environment,
                                @Value("${cashfree.api-version:2026-01-01}") String apiVersion) {
        this(appId, secretKey, environment, apiVersion, new HttpTransport());
    }

    public CashfreeAdminGateway(String appId, String secretKey, String environment, String apiVersion, Transport transport) {
        this.appId = appId == null ? "" : appId.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.environment = environment == null || environment.isBlank() ? "sandbox" : environment.trim();
        this.apiVersion = apiVersion == null || apiVersion.isBlank() ? "2026-01-01" : apiVersion.trim();
        this.transport = transport;
    }

    @PostConstruct
    void logMode() {
        if (!isConfigured()) {
            log.warn("Cashfree keys are not configured: refunds and payout checks for Cashfree payments are disabled");
        } else if (!isProduction()) {
            log.warn("Cashfree is configured for SANDBOX ({}): its payments are test payments, not real money", SANDBOX_BASE_URL);
        }
    }

    public boolean isConfigured() {
        return !appId.isBlank() && !secretKey.isBlank();
    }

    boolean isProduction() {
        return "production".equalsIgnoreCase(environment) || "prod".equalsIgnoreCase(environment);
    }

    String baseUrl() {
        return isProduction() ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL;
    }

    /**
     * Live state of the learner's payment. With a Cashfree payment ID it reads that payment; without one it
     * reads the order's payments and takes the successful one. The refunded amount is every refund on the
     * order that has not been cancelled or rejected, so money already on its way back is counted.
     */
    public GatewayPayment fetchPayment(String orderId, String cfPaymentId) {
        String order = requireOrderId(orderId);
        requireConfigured();
        String path = "/orders/" + encode(order) + "/payments";
        try {
            JSONObject payment;
            if (cfPaymentId != null && !cfPaymentId.isBlank() && !cfPaymentId.trim().equals(order)) {
                Response response = call("GET", path + "/" + encode(cfPaymentId.trim()), null);
                if (!response.ok()) {
                    throw failure("fetch payment " + cfPaymentId + " of order " + order, response);
                }
                payment = response.json();
            } else {
                Response response = call("GET", path, null);
                if (!response.ok()) {
                    throw failure("fetch payments of order " + order, response);
                }
                payment = successfulOrLatest(response.jsonArray());
                if (payment == null) {
                    return new GatewayPayment(null, "no_payment", 0L, 0L, order);
                }
            }
            String status = payment.optString("payment_status", "").toUpperCase(Locale.ROOT);
            return new GatewayPayment(
                    payment.optString("cf_payment_id", null),
                    "SUCCESS".equals(status) ? "captured" : status.toLowerCase(Locale.ROOT),
                    paise(payment.optBigDecimal("payment_amount", BigDecimal.ZERO)),
                    refundedPaise(order),
                    payment.optString("order_id", order));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw error("fetch payment of order " + order, e);
        }
    }

    /**
     * Refunds {@code amountPaise} to the learner. The refund ID comes from the receipt (adm-42 becomes adm42),
     * so a retry with the same receipt finds the refund it already made instead of refunding twice.
     */
    public GatewayRefund refund(String orderId, long amountPaise, String receipt, String note) {
        String order = requireOrderId(orderId);
        requireConfigured();
        if (amountPaise <= 0) {
            throw BusinessException.badRequest("Refund amount must be positive");
        }
        String refundId = refundId(receipt);
        String path = "/orders/" + encode(order) + "/refunds";
        try {
            Response existing = call("GET", path + "/" + encode(refundId), null);
            if (existing.ok()) {
                log.info("Cashfree refund {} already exists for order {}; using it", refundId, order);
                return toRefund(existing.json(), refundId);
            }
            if (existing.status() != 404) {
                // We cannot tell whether it exists, so do not risk refunding twice.
                throw failure("check refund " + refundId + " of order " + order, existing);
            }
            JSONObject body = new JSONObject()
                    .put("refund_amount", BigDecimal.valueOf(amountPaise, 2))
                    .put("refund_id", refundId)
                    .put("refund_note", truncate(note == null || note.isBlank() ? "JobSifarish refund" : note, 100))
                    .put("refund_speed", "STANDARD");
            Response created = call("POST", path, body.toString());
            if (!created.ok()) {
                throw failure("refund order " + order, created);
            }
            return toRefund(created.json(), refundId);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw error("refund order " + order, e);
        }
    }

    public GatewayRefund fetchRefund(String orderId, String refundId) {
        String order = requireOrderId(orderId);
        requireConfigured();
        if (refundId == null || refundId.isBlank()) {
            throw BusinessException.conflict("No Cashfree refund ID recorded for this payment");
        }
        try {
            Response response = call("GET", "/orders/" + encode(order) + "/refunds/" + encode(refundId.trim()), null);
            if (!response.ok()) {
                throw failure("fetch refund " + refundId + " of order " + order, response);
            }
            return toRefund(response.json(), refundId.trim());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw error("fetch refund " + refundId, e);
        }
    }

    // --------------------------------------------------------------------------------------------- helpers

    private long refundedPaise(String order) throws Exception {
        Response response = call("GET", "/orders/" + encode(order) + "/refunds", null);
        if (!response.ok()) {
            throw failure("list refunds of order " + order, response);
        }
        long total = 0;
        JSONArray refunds = response.jsonArray();
        for (int i = 0; i < refunds.length(); i++) {
            JSONObject refund = refunds.optJSONObject(i);
            if (refund == null) {
                continue;
            }
            String status = refund.optString("refund_status", "").toUpperCase(Locale.ROOT);
            if (!DEAD_REFUND_STATES.contains(status)) {
                total += paise(refund.optBigDecimal("refund_amount", BigDecimal.ZERO));
            }
        }
        return total;
    }

    private static JSONObject successfulOrLatest(JSONArray payments) {
        JSONObject latest = null;
        for (int i = 0; i < payments.length(); i++) {
            JSONObject p = payments.optJSONObject(i);
            if (p == null) {
                continue;
            }
            if ("SUCCESS".equalsIgnoreCase(p.optString("payment_status"))) {
                return p;
            }
            if (latest == null) {
                latest = p;
            }
        }
        return latest;
    }

    /** Cashfree refund states in admin's words: processed, failed or pending. */
    static GatewayRefund toRefund(JSONObject refund, String refundId) {
        String status = refund.optString("refund_status", "").toUpperCase(Locale.ROOT);
        String mapped = "SUCCESS".equals(status) ? "processed" : DEAD_REFUND_STATES.contains(status) ? "failed" : "pending";
        return new GatewayRefund(refund.optString("refund_id", refundId), mapped,
                paise(refund.optBigDecimal("refund_amount", BigDecimal.ZERO)));
    }

    private Response call(String method, String path, String body) throws Exception {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-client-id", appId);
        headers.put("x-client-secret", secretKey);
        headers.put("x-api-version", apiVersion);
        headers.put("Accept", "application/json");
        if (body != null) {
            headers.put("Content-Type", "application/json");
        }
        return transport.send(method, baseUrl() + path, headers, body);
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw BusinessException.unavailable("Cashfree gateway is not configured on this server");
        }
    }

    private static String requireOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw BusinessException.conflict("No Cashfree order ID recorded for this payment");
        }
        return orderId.trim();
    }

    private static BusinessException failure(String operation, Response response) {
        log.error("Cashfree call failed ({}): {}", operation, response.errorMessage());
        return BusinessException.badGateway("Cashfree rejected the request: " + response.errorMessage());
    }

    private static BusinessException error(String operation, Exception e) {
        log.error("Cashfree call failed ({}): {}", operation, e.getMessage());
        return BusinessException.badGateway("Cashfree gateway error: " + e.getMessage());
    }

    /** Letters and digits only, 3 to 40 characters. */
    static String refundId(String receipt) {
        String cleaned = receipt == null ? "" : receipt.replaceAll("[^A-Za-z0-9]", "");
        if (cleaned.length() < 3) {
            cleaned = "adm" + System.currentTimeMillis();
        }
        return truncate(cleaned, 40);
    }

    static long paise(BigDecimal rupees) {
        return rupees == null ? 0L : rupees.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    /** Real HTTPS calls: 10 s to connect, 15 s per request. */
    static final class HttpTransport implements Transport {
        private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

        @Override
        public Response send(String method, String url, Map<String, String> headers, String body) throws Exception {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15));
            headers.forEach(builder::header);
            builder.method(method, body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(response.statusCode(), response.body());
        }
    }
}
