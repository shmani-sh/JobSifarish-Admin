package com.jobSifarish.payment.enums;

import java.util.Locale;

/**
 * Lifecycle of the money a learner paid, as stored in {@code paymentdo.payment_receiving_status}.
 * The database keeps the exact strings the user application already writes, so both services
 * stay compatible; this enum gives the admin service one typed view and the allowed transitions.
 *
 * <pre>
 *  HELD_IN_ESCROW --(session completed)--> PAYOUT_HOLD --(hold elapsed + admin verifies & pays)--> DISBURSED
 *        |                                    |   ^
 *        |                         (dispute)  v   | (released to mentor)
 *        |                              DISPUTED_ON_HOLD
 *        +------------(cancel / refund decision)------------> REFUND_PENDING --> REFUNDED
 *                                                                    \--> REFUND_FAILED --(retry)--> REFUND_PENDING
 * </pre>
 */
public enum EscrowStatus {

    PENDING("PENDING"),
    FAILED("FAILED"),
    EXPIRED("EXPIRED"),
    HELD_IN_ESCROW("HELD_IN_ESCROW"),
    PAYOUT_HOLD("SESSION_COMPLETED_PAYMENT_PROCESSING"),
    CANCEL_COMPENSATION_PROCESSING("CANCEL_COMPENSATION_PROCESSING"),
    PAYOUT_INITIATED("PAYOUT_INITIATED"),
    PAYOUT_FAILED("PAYOUT_FAILED"),
    PAYOUT_REVERSED("PAYOUT_REVERSED"),
    DISPUTED_ON_HOLD("DISPUTED_ON_HOLD"),
    REFUND_PENDING("REFUND_PENDING"),
    REFUND_FAILED("REFUND_FAILED"),
    REFUNDED("REFUNDED_TO_LEARNER"),
    DISBURSED("DISBURSED"),
    UNKNOWN(null);

    private final String dbValue;

    EscrowStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    public String dbValue() {
        return dbValue;
    }

    public static EscrowStatus fromDb(String value) {
        if (value == null || value.isBlank()) {
            return HELD_IN_ESCROW;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (EscrowStatus status : values()) {
            if (status.dbValue != null && status.dbValue.equals(normalized)) {
                return status;
            }
        }
        // legacy spellings written by older code paths
        return switch (normalized) {
            case "PAYMENT_RECEIVED", "COMPLETED", "PAID_OUT" -> DISBURSED;
            case "REFUNDED" -> REFUNDED;
            case "PROCESSING", "PAYOUT_HOLD" -> PAYOUT_HOLD;
            case "REFUND_INITIATED" -> REFUND_PENDING;
            default -> UNKNOWN;
        };
    }

    /** Money still sits with the platform and may be refunded to the learner. */
    public boolean isRefundable() {
        return this == HELD_IN_ESCROW || this == PAYOUT_HOLD || this == DISPUTED_ON_HOLD
                || this == REFUND_FAILED || this == PAYOUT_FAILED || this == PAYOUT_REVERSED;
    }

    /** States eligible to enter payout verification & disbursement. */
    public boolean isPayoutEligible() {
        return this == PAYOUT_HOLD || this == CANCEL_COMPENSATION_PROCESSING
                || this == PAYOUT_FAILED || this == PAYOUT_REVERSED;
    }

    /** No further money movement is possible. */
    public boolean isFinal() {
        return this == DISBURSED || this == REFUNDED;
    }
}
