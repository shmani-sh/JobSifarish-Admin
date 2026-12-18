package com.jobSifarish.payment.report;

import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.EscrowStatus;

import java.util.Locale;
import java.util.Set;

/**
 * How one payment row counts in the reports, and on which day.
 *
 * <ul>
 *   <li><b>Received</b>: the learner paid (gateway status captured, or later refunded), on {@code paymentTime}.</li>
 *   <li><b>Refunded</b>: a refund was completed, on {@code refundCompletedAt} (or {@code refundedAt}).</li>
 *   <li><b>Paid to mentor</b>: the payout was released ({@code DISBURSED}), on {@code disbursedAt}.</li>
 *   <li><b>Commission</b>: earned with the payout. A cancelled session earns no commission.</li>
 *   <li><b>Cancellation fee</b>: kept when the learner cancelled, on the refund or payout day.</li>
 *   <li><b>Mentor penalty</b>: charged when the mentor cancelled or did not show up, on the refund day.</li>
 * </ul>
 */
public final class PaymentFigures {

    /** The learner's money arrived: captured now, or captured and refunded later. */
    public static final Set<String> PAID_STATUSES = Set.of("SUCCESS", "CAPTURED", "PAID", "COMPLETED", "REFUND_INITIATED", "REFUNDED");

    static final double DEFAULT_COMMISSION_PERCENTAGE = 10.0;

    private PaymentFigures() {
    }

    public static boolean isPaid(PaymentDO p) {
        return p.getPaymentStatus() != null
                && PAID_STATUSES.contains(p.getPaymentStatus().trim().toUpperCase(Locale.ROOT))
                && p.getPaymentTime() != null;
    }

    public static double gross(PaymentDO p) {
        return p.getPaymentAmount();
    }

    /** The day a refund was completed, or null when there is none (yet). */
    public static Long refundDoneAt(PaymentDO p) {
        Long at = p.getRefundCompletedAt() != null ? p.getRefundCompletedAt() : p.getRefundedAt();
        return at != null && refundAmount(p) > 0 ? at : null;
    }

    public static double refundAmount(PaymentDO p) {
        return p.getRefundAmount() != null ? p.getRefundAmount() : p.getPaymentAmount();
    }

    /** The day the payout was released, or null when it has not been. */
    public static Long disbursedAt(PaymentDO p) {
        return EscrowStatus.fromDb(p.getPaymentReceivingStatus()) == EscrowStatus.DISBURSED ? p.getDisbursedAt() : null;
    }

    public static boolean cancelled(PaymentDO p) {
        return p.getCancelledByRole() != null && !p.getCancelledByRole().isBlank();
    }

    private static double base(PaymentDO p) {
        return p.getSessionBaseAmount() != null && p.getSessionBaseAmount() > 0 ? p.getSessionBaseAmount() : p.getPaymentAmount();
    }

    /** Platform commission on a session that took place; zero for a cancelled one. */
    public static double commission(PaymentDO p) {
        if (cancelled(p)) {
            return 0.0;
        }
        if (p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0) {
            return Money.round(p.getPlatformCommissionAmount());
        }
        double pct = p.getPlatformCommissionPercentage() != null ? p.getPlatformCommissionPercentage() : DEFAULT_COMMISSION_PERCENTAGE;
        return Money.commission(base(p), pct);
    }

    /** The mentor's share: the payout for a session, or the compensation for a learner cancellation. */
    public static double net(PaymentDO p) {
        if (p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0) {
            return Money.round(p.getNetPayoutAmount());
        }
        if (cancelled(p)) {
            return p.getMentorCompensationAmount() != null ? Money.round(p.getMentorCompensationAmount()) : 0.0;
        }
        return Money.subtract(base(p), commission(p));
    }

    private static double cancellationFee(PaymentDO p) {
        return p.getPlatformCancellationFee() != null && p.getPlatformCancellationFee() > 0 ? p.getPlatformCancellationFee() : 0.0;
    }

    /** Fee the platform kept from the learner's payment when the learner cancelled. */
    public static double learnerCancellationFee(PaymentDO p) {
        return "LEARNER".equalsIgnoreCase(trim(p.getCancelledByRole())) ? cancellationFee(p) : 0.0;
    }

    /** Settled on the refund day, or on the payout day when there was no refund. */
    public static Long learnerCancellationFeeAt(PaymentDO p) {
        Long refund = refundDoneAt(p);
        return refund != null ? refund : disbursedAt(p);
    }

    /** Penalty charged to the mentor (collected through the mentor's dues). */
    public static double mentorPenalty(PaymentDO p) {
        return "MENTOR".equalsIgnoreCase(trim(p.getCancelledByRole())) ? cancellationFee(p) : 0.0;
    }

    public static Long mentorPenaltyAt(PaymentDO p) {
        if (p.getRefundCompletedAt() != null) return p.getRefundCompletedAt();
        if (p.getRefundedAt() != null) return p.getRefundedAt();
        return p.getRefundInitiatedAt();
    }

    public static double gatewayCharge(PaymentDO p) {
        return p.getLearnerGatewayCharge() != null ? p.getLearnerGatewayCharge() : 0.0;
    }

    /** Fee + tax the gateway really charged, or null when not known yet. */
    public static Double gatewayActual(PaymentDO p) {
        if (p.getGatewayFeeActual() == null) return null;
        return p.getGatewayFeeActual() + (p.getGatewayTaxActual() != null ? p.getGatewayTaxActual() : 0.0);
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
