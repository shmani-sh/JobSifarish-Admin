package com.jobSifarish.payment.report;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * What has happened to a payment so far. A payment can have more than one outcome: a learner cancellation
 * that was refunded is both {@link #CANCELLED_BY_LEARNER} and {@link #REFUNDED}.
 *
 * <p>{@code PaymentSpecifications.outcome(...)} is the same rule as a database filter; keep the two in step.
 */
public enum PaymentOutcome {
    /** Session took place and the mentor has been paid. */
    PAID_OUT("Paid out"),
    /** Session took place (or compensation is due); the mentor is not paid yet. */
    AWAITING_PAYOUT("Awaiting payout"),
    /** Paid for a session that has not happened yet. */
    UPCOMING("Upcoming"),
    CANCELLED_BY_LEARNER("Cancelled by learner"),
    /** The mentor cancelled or did not show up. */
    CANCELLED_BY_MENTOR("Cancelled by mentor"),
    /** A refund was completed. */
    REFUNDED("Refunded"),
    /** A refund was started and has not completed, or it failed. */
    REFUND_IN_PROGRESS("Refund in progress"),
    /** An open dispute. */
    DISPUTED("Disputed"),
    /** The order was created but never paid. */
    UNPAID("Unpaid");

    public static final String ALLOWED = "PAID_OUT, AWAITING_PAYOUT, UPCOMING, CANCELLED_BY_LEARNER, CANCELLED_BY_MENTOR, "
            + "REFUNDED, REFUND_IN_PROGRESS, DISPUTED, UNPAID";

    /** Stored escrow values (current and older spellings) per stage. */
    public static final Set<String> PAID_OUT_STATUSES = Set.of(EscrowStatus.DISBURSED.dbValue(), "PAYMENT_RECEIVED", "COMPLETED", "PAID_OUT");
    public static final Set<String> AWAITING_STATUSES = Set.of(EscrowStatus.PAYOUT_HOLD.dbValue(), "PROCESSING", "PAYOUT_HOLD",
            EscrowStatus.CANCEL_COMPENSATION_PROCESSING.dbValue(), EscrowStatus.PAYOUT_INITIATED.dbValue(),
            EscrowStatus.PAYOUT_FAILED.dbValue(), EscrowStatus.PAYOUT_REVERSED.dbValue());
    public static final Set<String> REFUND_WAITING_STATUSES = Set.of(EscrowStatus.REFUND_PENDING.dbValue(),
            EscrowStatus.REFUND_FAILED.dbValue(), "REFUND_INITIATED");

    private final String label;

    PaymentOutcome(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Every outcome of the payment. */
    public static Set<PaymentOutcome> of(PaymentDO p) {
        EnumSet<PaymentOutcome> set = EnumSet.noneOf(PaymentOutcome.class);
        if (!PaymentFigures.isPaid(p)) {
            set.add(UNPAID);
            return set;
        }
        String escrow = p.getPaymentReceivingStatus() == null ? "" : p.getPaymentReceivingStatus().trim().toUpperCase(Locale.ROOT);
        String role = p.getCancelledByRole() == null ? "" : p.getCancelledByRole().trim().toUpperCase(Locale.ROOT);
        boolean refunded = PaymentFigures.refundDoneAt(p) != null;

        if (PAID_OUT_STATUSES.contains(escrow)) set.add(PAID_OUT);
        if (AWAITING_STATUSES.contains(escrow)) set.add(AWAITING_PAYOUT);
        if ((escrow.isEmpty() || escrow.equals(EscrowStatus.HELD_IN_ESCROW.dbValue())) && role.isEmpty()) set.add(UPCOMING);
        if (role.equals("LEARNER")) set.add(CANCELLED_BY_LEARNER);
        if (role.equals("MENTOR")) set.add(CANCELLED_BY_MENTOR);
        if (refunded) set.add(REFUNDED);
        if (REFUND_WAITING_STATUSES.contains(escrow)
                || (!refunded && "REFUND_INITIATED".equalsIgnoreCase(trim(p.getPaymentStatus())))) {
            set.add(REFUND_IN_PROGRESS);
        }
        if (DisputeStatus.RAISED.name().equalsIgnoreCase(trim(p.getDisputeStatus()))
                || escrow.equals(EscrowStatus.DISPUTED_ON_HOLD.dbValue())) {
            set.add(DISPUTED);
        }
        return set;
    }

    public static boolean matches(PaymentDO p, Set<PaymentOutcome> wanted) {
        if (wanted == null || wanted.isEmpty()) return true;
        for (PaymentOutcome o : of(p)) {
            if (wanted.contains(o)) return true;
        }
        return false;
    }

    /** {@code outcome=REFUNDED,CANCELLED_BY_LEARNER} or repeated parameters; empty or ALL means any. */
    public static Set<PaymentOutcome> parse(Collection<String> values) {
        EnumSet<PaymentOutcome> set = EnumSet.noneOf(PaymentOutcome.class);
        if (values == null) return set;
        for (String value : values) {
            if (value == null) continue;
            for (String part : value.split(",")) {
                String v = part.trim().toUpperCase(Locale.ROOT);
                if (v.isEmpty() || v.equals("ALL")) continue;
                try {
                    set.add(PaymentOutcome.valueOf(v));
                } catch (IllegalArgumentException e) {
                    throw BusinessException.badRequest("Invalid outcome '" + part.trim() + "'. Allowed: " + ALLOWED);
                }
            }
        }
        return set;
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
