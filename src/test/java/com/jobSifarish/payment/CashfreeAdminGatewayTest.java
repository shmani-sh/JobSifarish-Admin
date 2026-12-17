package com.jobSifarish.payment;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway.Response;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cashfree adapter against a fake Cashfree: request shapes, status mapping, rupees to paise, no double refunds. */
class CashfreeAdminGatewayTest {

    private static final String SANDBOX = "https://sandbox.cashfree.com/pg";

    /** Answers by "METHOD path" and records every request. Unknown requests get 404. */
    static final class FakeCashfree implements CashfreeAdminGateway.Transport {
        final Map<String, Response> answers = new HashMap<>();
        final List<String> calls = new ArrayList<>();
        final List<String> bodies = new ArrayList<>();
        Map<String, String> lastHeaders;

        FakeCashfree answer(String methodAndPath, int status, String body) {
            answers.put(methodAndPath, new Response(status, body));
            return this;
        }

        @Override
        public Response send(String method, String url, Map<String, String> headers, String body) {
            String key = method + " " + url.replace(SANDBOX, "").replace("https://api.cashfree.com/pg", "");
            calls.add(key);
            bodies.add(body);
            lastHeaders = headers;
            return answers.getOrDefault(key, new Response(404, "{\"code\":\"refund_not_found\",\"message\":\"not found\"}"));
        }
    }

    private final FakeCashfree fake = new FakeCashfree();
    private final CashfreeAdminGateway gateway = new CashfreeAdminGateway("app_id", "secret", "sandbox", "2026-01-01", fake);

    private static String payment(String status, String amount) {
        return "{\"cf_payment_id\":\"5114910\",\"order_id\":\"JS1\",\"payment_status\":\"" + status
                + "\",\"payment_amount\":" + amount + "}";
    }

    @Test
    void fetchPayment_mapsSuccessToCaptured_andCountsEveryRefundThatCanStillMoveMoney() {
        fake.answer("GET /orders/JS1/payments/5114910", 200, payment("SUCCESS", "1000.00"))
                .answer("GET /orders/JS1/refunds", 200, "["
                        + "{\"refund_id\":\"a\",\"refund_status\":\"SUCCESS\",\"refund_amount\":100.50},"
                        + "{\"refund_id\":\"b\",\"refund_status\":\"PENDING\",\"refund_amount\":200},"
                        + "{\"refund_id\":\"c\",\"refund_status\":\"ONHOLD\",\"refund_amount\":0.25},"
                        + "{\"refund_id\":\"d\",\"refund_status\":\"CANCELLED\",\"refund_amount\":300}]");

        GatewayPayment live = gateway.fetchPayment("JS1", "5114910");

        assertThat(live.isCaptured()).isTrue();
        assertThat(live.id()).isEqualTo("5114910");
        assertThat(live.orderId()).isEqualTo("JS1");
        assertThat(live.amountPaise()).isEqualTo(100_000L);
        assertThat(live.amountRefundedPaise()).isEqualTo(10_050L + 20_000L + 25L); // cancelled refund not counted
        assertThat(fake.lastHeaders).containsEntry("x-client-id", "app_id")
                .containsEntry("x-client-secret", "secret")
                .containsEntry("x-api-version", "2026-01-01");
    }

    @Test
    void fetchPayment_withoutPaymentId_takesTheSuccessfulPaymentOfTheOrder() {
        fake.answer("GET /orders/JS1/payments", 200, "[" + payment("FAILED", "1.00") + "," + payment("SUCCESS", "499.99") + "]")
                .answer("GET /orders/JS1/refunds", 200, "[]");

        GatewayPayment live = gateway.fetchPayment("JS1", null);
        assertThat(live.isCaptured()).isTrue();
        assertThat(live.amountPaise()).isEqualTo(49_999L);
        assertThat(live.amountRefundedPaise()).isZero();

        // the order ID in place of a payment ID (what admin falls back to) also reads the order's payments
        assertThat(gateway.fetchPayment("JS1", "JS1").isCaptured()).isTrue();
    }

    @Test
    void fetchPayment_reportsUnpaidOrdersAsNotCaptured() {
        fake.answer("GET /orders/JS1/payments", 200, "[]");
        GatewayPayment none = gateway.fetchPayment("JS1", null);
        assertThat(none.isCaptured()).isFalse();
        assertThat(none.status()).isEqualTo("no_payment");

        fake.answer("GET /orders/JS1/payments", 200, "[" + payment("FAILED", "1.00") + "]")
                .answer("GET /orders/JS1/refunds", 200, "[]");
        assertThat(gateway.fetchPayment("JS1", null).status()).isEqualTo("failed");
    }

    @Test
    void fetchPayment_cashfreeErrorIsReportedNotGuessed() {
        fake.answer("GET /orders/JS1/payments/5114910", 401, "{\"code\":\"authentication_failed\",\"message\":\"bad key\"}");

        assertThatThrownBy(() -> gateway.fetchPayment("JS1", "5114910"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("authentication_failed")
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void refund_createsOneRefundWithAStableIdFromTheReceipt() {
        fake.answer("POST /orders/JS1/refunds", 200,
                "{\"refund_id\":\"adm42\",\"refund_status\":\"PENDING\",\"refund_amount\":1000.00}");

        GatewayRefund refund = gateway.refund("JS1", 100_000L, "adm-42", "JobSifarish refund, payment 42");

        assertThat(fake.calls).containsExactly("GET /orders/JS1/refunds/adm42", "POST /orders/JS1/refunds");
        JSONObject body = new JSONObject(fake.bodies.get(1));
        assertThat(body.getBigDecimal("refund_amount")).isEqualByComparingTo("1000.00");
        assertThat(body.getString("refund_id")).isEqualTo("adm42");
        assertThat(body.getString("refund_speed")).isEqualTo("STANDARD");
        assertThat(refund.id()).isEqualTo("adm42");
        assertThat(refund.amountPaise()).isEqualTo(100_000L);
        assertThat(refund.isProcessed()).isFalse();
        assertThat(refund.isFailed()).isFalse();
    }

    @Test
    void refund_retryWithTheSameReceiptReturnsTheExistingRefundInsteadOfRefundingTwice() {
        fake.answer("GET /orders/JS1/refunds/adm42", 200,
                "{\"refund_id\":\"adm42\",\"refund_status\":\"SUCCESS\",\"refund_amount\":1000}");

        GatewayRefund refund = gateway.refund("JS1", 100_000L, "adm-42", null);

        assertThat(refund.isProcessed()).isTrue();
        assertThat(fake.calls).containsExactly("GET /orders/JS1/refunds/adm42");
    }

    @Test
    void refund_whenCashfreeCannotSayIfTheRefundExists_doesNotRefund() {
        fake.answer("GET /orders/JS1/refunds/adm42", 500, "{\"message\":\"internal\"}");

        assertThatThrownBy(() -> gateway.refund("JS1", 100_000L, "adm-42", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("HTTP 500");
        assertThat(fake.calls).doesNotContain("POST /orders/JS1/refunds");
    }

    @Test
    void refund_rejectedByCashfreeIsAnError() {
        fake.answer("POST /orders/JS1/refunds", 400, "{\"code\":\"refund_amount_invalid\",\"message\":\"too much\"}");

        assertThatThrownBy(() -> gateway.refund("JS1", 100_000L, "adm-42", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("refund_amount_invalid");
    }

    @Test
    void fetchRefund_mapsCashfreeStatesToAdminStates() {
        String[][] cases = {{"SUCCESS", "processed"}, {"PENDING", "pending"}, {"ONHOLD", "pending"},
                {"CANCELLED", "failed"}, {"REJECTED", "failed"}};
        for (String[] c : cases) {
            fake.answer("GET /orders/JS1/refunds/adm42", 200,
                    "{\"refund_id\":\"adm42\",\"refund_status\":\"" + c[0] + "\",\"refund_amount\":10}");
            assertThat(gateway.fetchRefund("JS1", "adm42").status()).as(c[0]).isEqualTo(c[1]);
        }
    }

    @Test
    void withoutKeys_everyCallIs503AndNothingIsSent() {
        CashfreeAdminGateway unconfigured = new CashfreeAdminGateway("", "", "sandbox", null, fake);

        assertThat(unconfigured.isConfigured()).isFalse();
        for (Runnable call : List.<Runnable>of(
                () -> unconfigured.fetchPayment("JS1", "5114910"),
                () -> unconfigured.refund("JS1", 100L, "adm-42", null),
                () -> unconfigured.fetchRefund("JS1", "adm42"))) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("not configured")
                    .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        }
        assertThat(fake.calls).isEmpty();
    }

    @Test
    void missingOrderIdIsAConflict() {
        assertThatThrownBy(() -> gateway.fetchPayment(null, "5114910"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("No Cashfree order ID");
        assertThatThrownBy(() -> gateway.refund(" ", 100L, "adm-42", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("No Cashfree order ID");
        assertThat(fake.calls).isEmpty();
    }

    @Test
    void productionKeysTalkToTheProductionApi() {
        List<String> urls = new ArrayList<>();
        CashfreeAdminGateway prod = new CashfreeAdminGateway("app", "secret", "production", null, (method, url, headers, body) -> {
            urls.add(url);
            return new Response(200, "{\"refund_id\":\"adm42\",\"refund_status\":\"SUCCESS\",\"refund_amount\":1}");
        });

        prod.fetchRefund("JS1", "adm42");
        assertThat(urls).containsExactly("https://api.cashfree.com/pg/orders/JS1/refunds/adm42");
    }
}
