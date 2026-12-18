// Paytm is not used (disabled 18 Dec 2026). Uncomment this file to restore it.
//
// package com.jobSifarish.payment.gateway;
//
// import com.jobSifarish.exception.BusinessException;
// import com.jobSifarish.payment.Money;
// import com.jobSifarish.payment.entity.PaymentDO;
// import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
// import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
// import lombok.extern.slf4j.Slf4j;
// import org.json.JSONObject;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.stereotype.Component;
//
// import java.net.URI;
// import java.net.http.HttpClient;
// import java.net.http.HttpRequest;
// import java.net.http.HttpResponse;
// import java.nio.charset.StandardCharsets;
// import java.time.Duration;
// import java.util.Locale;
// import java.util.UUID;
//
// /**
//  * Paytm Payment Gateway client for the Admin service (order status verification, refunds, and refund status).
//  * Mirrors RazorpayGateway failure semantics: if neither live keys nor mock-mode are active, operations throw 503.
//  */
// @Slf4j
// @Component
// public class PaytmAdminGateway {
//
//     private final HttpClient httpClient = HttpClient.newBuilder()
//             .connectTimeout(Duration.ofSeconds(10))
//             .build();
//
//     private final String merchantId;
//     private final String merchantKey;
//     private final String baseUrl;
//     private final boolean mockModeEnabled;
//
//     public PaytmAdminGateway(
//             @Value("${paytm.mid:}") String merchantId,
//             @Value("${paytm.merchant-key:}") String merchantKey,
//             @Value("${paytm.base-url:https://securegw-stage.paytm.in}") String baseUrl,
//             @Value("${paytm.mock-mode.enabled:false}") boolean mockModeEnabled) {
//         this.merchantId = merchantId == null ? "" : merchantId.trim();
//         this.merchantKey = merchantKey == null ? "" : merchantKey.trim();
//         this.baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://securegw-stage.paytm.in"
//                 : (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl.trim());
//         this.mockModeEnabled = mockModeEnabled;
//     }
//
//     public boolean isLiveConfigured() {
//         return !merchantId.isBlank() && !PaytmChecksumUtil.isBlankOrPlaceholderKey(merchantKey);
//     }
//
//     public boolean isConfigured() {
//         return isLiveConfigured() || mockModeEnabled;
//     }
//
//     public boolean isMockId(String id) {
//         return id != null && (id.startsWith("ORDER_PAYTM_MOCK_")
//                 || id.startsWith("TXN_PAYTM_MOCK_")
//                 || id.startsWith("RFND_PAYTM_MOCK_")
//                 || id.startsWith("order_mock_")
//                 || id.startsWith("pay_mock_")
//                 || id.startsWith("rfnd_mock_"));
//     }
//
//     public GatewayPayment fetchPayment(PaymentDO payment) {
//         String orderId = payment.getOrderId();
//         String txnId = payment.getTransactionId();
//         if (!isLiveConfigured() || isMockId(orderId) || isMockId(txnId)) {
//             if (!isLiveConfigured() && !mockModeEnabled) {
//                 throw BusinessException.unavailable("Paytm gateway is not configured on this server");
//             }
//             if (mockModeEnabled || isLiveConfigured()) {
//                 long recordedPaise = Money.toPaise(payment.getPaymentAmount());
//                 long refundedPaise = Money.toPaise(payment.getRefundAmount() == null ? 0.0 : payment.getRefundAmount());
//                 String mockStatus = payment.isCaptured() ? "captured" : "pending";
//                 return new GatewayPayment(
//                         txnId != null ? txnId : orderId,
//                         mockStatus,
//                         recordedPaise,
//                         refundedPaise,
//                         orderId);
//             }
//         }
//         if (orderId == null || orderId.isBlank()) {
//             throw BusinessException.conflict("No Paytm orderId recorded for this payment");
//         }
//         try {
//             JSONObject body = new JSONObject();
//             body.put("mid", merchantId);
//             body.put("orderId", orderId.trim());
//
//             String checksum = PaytmChecksumUtil.generateSignature(body.toString(), merchantKey);
//             JSONObject payload = new JSONObject();
//             payload.put("body", body);
//             payload.put("head", new JSONObject().put("signature", checksum));
//
//             HttpResponse<String> resp = postJson(baseUrl + "/v3/order/status", payload.toString());
//             if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
//                 throw BusinessException.badGateway("Paytm order status check returned HTTP " + resp.statusCode());
//             }
//             JSONObject json = new JSONObject(resp.body());
//             JSONObject respBody = json.optJSONObject("body");
//             JSONObject resultInfo = respBody != null ? respBody.optJSONObject("resultInfo") : null;
//             String resultStatus = resultInfo != null ? resultInfo.optString("resultStatus", "") : "";
//             String returnedTxnId = respBody != null ? respBody.optString("txnId", txnId) : txnId;
//             double amountInr = respBody != null ? respBody.optDouble("txnAmount", payment.getPaymentAmount()) : payment.getPaymentAmount();
//             double refundedInr = respBody != null ? respBody.optDouble("refundAmt", 0.0) : 0.0;
//             String normalizedStatus = switch (resultStatus.toUpperCase(Locale.ROOT)) {
//                 case "TXN_SUCCESS" -> "captured";
//                 case "PENDING" -> "pending";
//                 case "TXN_FAILURE" -> "failed";
//                 default -> resultStatus.toLowerCase(Locale.ROOT);
//             };
//             return new GatewayPayment(returnedTxnId, normalizedStatus, Money.toPaise(amountInr), Money.toPaise(refundedInr), orderId);
//         } catch (BusinessException e) {
//             throw e;
//         } catch (Exception e) {
//             log.error("Paytm fetchPayment failed for order {}: {}", orderId, e.getMessage());
//             throw BusinessException.badGateway("Paytm gateway error: " + e.getMessage());
//         }
//     }
//
//     public GatewayRefund refund(PaymentDO payment, long amountPaise, String receipt) {
//         String orderId = payment.getOrderId();
//         String txnId = payment.getTransactionId();
//         if (!isLiveConfigured() || isMockId(orderId) || isMockId(txnId)) {
//             if (!isLiveConfigured() && !mockModeEnabled) {
//                 throw BusinessException.unavailable("Paytm gateway is not configured on this server");
//             }
//             String mockRefundId = "RFND_PAYTM_MOCK_" + shortUuid();
//             return new GatewayRefund(mockRefundId, "initiated", amountPaise);
//         }
//         if (orderId == null || orderId.isBlank() || txnId == null || txnId.isBlank()) {
//             throw BusinessException.conflict("Paytm orderId and txnId are required to issue a refund");
//         }
//         try {
//             String refId = (receipt != null && !receipt.isBlank()) ? receipt : "adm_ptm_" + shortUuid();
//             JSONObject body = new JSONObject();
//             body.put("mid", merchantId);
//             body.put("txnType", "REFUND");
//             body.put("orderId", orderId.trim());
//             body.put("txnId", txnId.trim());
//             body.put("refId", refId);
//             body.put("refundAmount", String.format(Locale.ROOT, "%.2f", amountPaise / 100.0));
//
//             String checksum = PaytmChecksumUtil.generateSignature(body.toString(), merchantKey);
//             JSONObject head = new JSONObject();
//             head.put("txnToken", checksum);
//             head.put("signature", checksum);
//
//             JSONObject payload = new JSONObject();
//             payload.put("body", body);
//             payload.put("head", head);
//
//             HttpResponse<String> resp = postJson(baseUrl + "/refund/apply", payload.toString());
//             if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
//                 throw BusinessException.badGateway("Paytm refund returned HTTP " + resp.statusCode());
//             }
//             JSONObject json = new JSONObject(resp.body());
//             JSONObject respBody = json.optJSONObject("body");
//             JSONObject resultInfo = respBody != null ? respBody.optJSONObject("resultInfo") : null;
//             String resultStatus = resultInfo != null ? resultInfo.optString("resultStatus", "") : "";
//             String refundId = respBody != null ? respBody.optString("refundId", refId) : refId;
//
//             String mappedStatus = switch (resultStatus.toUpperCase(Locale.ROOT)) {
//                 case "TXN_SUCCESS", "SUCCESS" -> "processed";
//                 case "PENDING" -> "initiated";
//                 case "TXN_FAILURE", "FAILURE", "FAILED" -> "failed";
//                 default -> "initiated";
//             };
//             return new GatewayRefund(refundId, mappedStatus, amountPaise);
//         } catch (BusinessException e) {
//             throw e;
//         } catch (Exception e) {
//             log.error("Paytm refund failed for order {}: {}", orderId, e.getMessage());
//             throw BusinessException.badGateway("Paytm refund request failed: " + e.getMessage());
//         }
//     }
//
//     public GatewayRefund fetchRefund(PaymentDO payment, String refundId) {
//         long fallbackPaise = Money.toPaise(payment.getRefundAmount() == null ? payment.getPaymentAmount() : payment.getRefundAmount());
//         if (!isLiveConfigured() || isMockId(refundId) || isMockId(payment.getOrderId())) {
//             if (!isLiveConfigured() && !mockModeEnabled) {
//                 throw BusinessException.unavailable("Paytm gateway is not configured on this server");
//             }
//             return new GatewayRefund(refundId, "processed", fallbackPaise);
//         }
//         try {
//             JSONObject body = new JSONObject();
//             body.put("mid", merchantId);
//             if (payment.getOrderId() != null && !payment.getOrderId().isBlank()) {
//                 body.put("orderId", payment.getOrderId().trim());
//             }
//             body.put("refId", refundId.trim());
//
//             String checksum = PaytmChecksumUtil.generateSignature(body.toString(), merchantKey);
//             JSONObject payload = new JSONObject();
//             payload.put("body", body);
//             payload.put("head", new JSONObject().put("signature", checksum));
//
//             HttpResponse<String> resp = postJson(baseUrl + "/v2/refund/status", payload.toString());
//             if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
//                 throw BusinessException.badGateway("Paytm refund status returned HTTP " + resp.statusCode());
//             }
//             JSONObject json = new JSONObject(resp.body());
//             JSONObject respBody = json.optJSONObject("body");
//             JSONObject resultInfo = respBody != null ? respBody.optJSONObject("resultInfo") : null;
//             String resultStatus = resultInfo != null ? resultInfo.optString("resultStatus", "") : "";
//             String normalized = switch (resultStatus.toUpperCase(Locale.ROOT)) {
//                 case "TXN_SUCCESS", "SUCCESS" -> "processed";
//                 case "TXN_FAILURE", "FAILURE", "FAILED" -> "failed";
//                 default -> "initiated";
//             };
//             double amt = respBody != null ? respBody.optDouble("refundAmount", fallbackPaise / 100.0) : fallbackPaise / 100.0;
//             return new GatewayRefund(refundId, normalized, Money.toPaise(amt));
//         } catch (BusinessException e) {
//             throw e;
//         } catch (Exception e) {
//             log.warn("Paytm fetchRefund failed for {}: {}", refundId, e.getMessage());
//             throw BusinessException.badGateway("Paytm refund status check failed: " + e.getMessage());
//         }
//     }
//
//     private HttpResponse<String> postJson(String fullUrl, String jsonBody) throws Exception {
//         HttpRequest req = HttpRequest.newBuilder()
//                 .uri(URI.create(fullUrl))
//                 .timeout(Duration.ofSeconds(15))
//                 .header("Content-Type", "application/json")
//                 .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
//                 .build();
//         return httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
//     }
//
//     private static String shortUuid() {
//         return UUID.randomUUID().toString().replace("-", "").substring(0, 14);
//     }
// }
