package com.jobSifarish.payment.enums;

import java.util.Locale;

/** Learner dispute state on a payment ({@code paymentdo.dispute_status}); DB strings unchanged. */
public enum DisputeStatus {
    NONE,
    RAISED,
    RESOLVED,
    RESOLVED_REFUNDED;

    public static DisputeStatus fromDb(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return NONE;
        }
    }
}
