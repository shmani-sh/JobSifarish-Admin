package com.jobSifarish.payment.gateway;

import java.util.Map;

/**
 * Shared gateway records (payment, refund, charges). The gateway calls themselves are in {@link CashfreeAdminGateway};
 * an interface so the business rules can be unit-tested without network calls.
 */
public interface PaymentGateway {

    boolean isConfigured();

    /** Live state of a learner payment at the gateway (source of truth, not our database). */
    GatewayPayment fetchPayment(String gatewayPaymentId);

    /** Issues a refund of {@code amountPaise} back to the learner's original payment method. */
    GatewayRefund refund(String gatewayPaymentId, long amountPaise, String receipt, Map<String, String> notes);

    GatewayRefund fetchRefund(String gatewayPaymentId, String refundId);

    /** Actual fee/tax charged by the gateway for a captured payment, if supported by the gateway. */
    default java.util.Optional<GatewayCharges> fetchCharges(String transactionId) {
        return java.util.Optional.empty();
    }

    record GatewayCharges(long feePaise, long taxPaise, String method, boolean international) {
    }

    record GatewayPayment(String id, String status, long amountPaise, long amountRefundedPaise, String orderId) {
        public boolean isCaptured() {
            return "captured".equalsIgnoreCase(status);
        }
    }

    record GatewayRefund(String id, String status, long amountPaise) {
        public boolean isProcessed() {
            return "processed".equalsIgnoreCase(status);
        }

        public boolean isFailed() {
            return "failed".equalsIgnoreCase(status);
        }
    }
}
