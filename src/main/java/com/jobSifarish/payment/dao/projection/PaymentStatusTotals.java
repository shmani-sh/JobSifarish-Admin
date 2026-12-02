package com.jobSifarish.payment.dao.projection;

/** Totals of payments grouped by (escrow status, upper-cased gateway payment status). */
public interface PaymentStatusTotals {

    /** Raw {@code paymentReceivingStatus} column value (map it with {@code EscrowStatus.fromDb}). */
    String getReceivingStatus();

    String getPaymentStatus();

    Long getTotal();

    Number getGross();

    Number getCommission();

    Number getNet();

    Number getGatewayCharges();
}
