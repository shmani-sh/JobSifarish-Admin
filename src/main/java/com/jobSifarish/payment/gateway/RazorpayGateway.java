// Razorpay is not used (disabled 18 Dec 2026). Uncomment this file to restore it.
//
// package com.jobSifarish.payment.gateway;
//
// import com.jobSifarish.exception.BusinessException;
// import com.razorpay.Payment;
// import com.razorpay.RazorpayClient;
// import com.razorpay.RazorpayException;
// import com.razorpay.Refund;
// import lombok.extern.slf4j.Slf4j;
// import org.json.JSONObject;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.stereotype.Component;
//
// import java.util.Map;
//
// /**
//  * Razorpay implementation. If the API keys are not configured the service still starts, but every
//  * money operation fails with 503 instead of pretending to succeed.
//  */
// @Slf4j
// @Component
// public class RazorpayGateway implements PaymentGateway {
//
//     private final RazorpayClient client;
//
//     public RazorpayGateway(@Value("${razorpay.keyId:}") String keyId,
//                            @Value("${razorpay.keySecret:}") String keySecret) {
//         RazorpayClient created = null;
//         if (keyId != null && !keyId.isBlank() && keySecret != null && !keySecret.isBlank()) {
//             try {
//                 created = new RazorpayClient(keyId.trim(), keySecret.trim());
//             } catch (RazorpayException e) {
//                 log.error("Razorpay client could not be created: {}", e.getMessage());
//             }
//         } else {
//             log.warn("Razorpay keys are not configured: refunds and payout verification are disabled");
//         }
//         this.client = created;
//     }
//
//     @Override
//     public boolean isConfigured() {
//         return client != null;
//     }
//
//     @Override
//     public GatewayPayment fetchPayment(String gatewayPaymentId) {
//         RazorpayClient rz = requireClient();
//         try {
//             Payment payment = rz.payments.fetch(gatewayPaymentId);
//             JSONObject json = payment.toJson();
//             return new GatewayPayment(json.optString("id"), json.optString("status"),
//                     json.optLong("amount"), json.optLong("amount_refunded"), json.optString("order_id", null));
//         } catch (RazorpayException e) {
//             throw gatewayError("fetch payment " + gatewayPaymentId, e);
//         }
//     }
//
//     @Override
//     public GatewayRefund refund(String gatewayPaymentId, long amountPaise, String receipt, Map<String, String> notes) {
//         RazorpayClient rz = requireClient();
//         try {
//             JSONObject request = new JSONObject();
//             request.put("amount", amountPaise);
//             request.put("speed", "normal");
//             if (receipt != null) {
//                 request.put("receipt", receipt);
//             }
//             if (notes != null && !notes.isEmpty()) {
//                 request.put("notes", new JSONObject(notes));
//             }
//             Refund refund = rz.payments.refund(gatewayPaymentId, request);
//             return toRefund(refund);
//         } catch (RazorpayException e) {
//             throw gatewayError("refund payment " + gatewayPaymentId, e);
//         }
//     }
//
//     @Override
//     public GatewayRefund fetchRefund(String gatewayPaymentId, String refundId) {
//         RazorpayClient rz = requireClient();
//         try {
//             return toRefund(rz.payments.fetchRefund(gatewayPaymentId, refundId));
//         } catch (RazorpayException e) {
//             throw gatewayError("fetch refund " + refundId, e);
//         }
//     }
//
//     @Override
//     public java.util.Optional<GatewayCharges> fetchCharges(String transactionId) {
//         if (client == null || transactionId == null || transactionId.isBlank()) {
//             return java.util.Optional.empty();
//         }
//         try {
//             Payment fetched = client.payments.fetch(transactionId.trim());
//             return chargesFrom(fetched != null ? fetched.toJson() : null);
//         } catch (RazorpayException e) {
//             String message = e.getMessage() != null ? e.getMessage() : "";
//             if (message.contains("BAD_REQUEST_ERROR") || message.contains("does not exist")) {
//                 return java.util.Optional.empty();
//             }
//             throw new IllegalStateException("Razorpay fee lookup failed for " + transactionId + ": " + message, e);
//         }
//     }
//
//     static java.util.Optional<GatewayCharges> chargesFrom(JSONObject payment) {
//         if (payment == null || !payment.has("fee") || payment.isNull("fee")) {
//             return java.util.Optional.empty();
//         }
//         return java.util.Optional.of(new GatewayCharges(
//                 payment.optLong("fee", 0L),
//                 payment.isNull("tax") ? 0L : payment.optLong("tax", 0L),
//                 payment.optString("method", null),
//                 payment.optBoolean("international", false)));
//     }
//
//     private GatewayRefund toRefund(Refund refund) {
//         JSONObject json = refund.toJson();
//         return new GatewayRefund(json.optString("id"), json.optString("status"), json.optLong("amount"));
//     }
//
//     private RazorpayClient requireClient() {
//         if (client == null) {
//             throw BusinessException.unavailable("Payment gateway is not configured on this server");
//         }
//         return client;
//     }
//
//     private BusinessException gatewayError(String operation, RazorpayException e) {
//         log.error("Razorpay call failed ({}): {}", operation, e.getMessage());
//         return BusinessException.badGateway("Payment gateway rejected the request: " + e.getMessage());
//     }
// }
