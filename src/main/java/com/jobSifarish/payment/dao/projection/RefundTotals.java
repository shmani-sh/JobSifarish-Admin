package com.jobSifarish.payment.dao.projection;

/** Number and amount of refunds per refund state. */
public interface RefundTotals {

    /** Raw {@code paymentReceivingStatus} column value (map it with {@code EscrowStatus.fromDb}). */
    String getReceivingStatus();

    Long getTotal();

    Number getAmount();
}
