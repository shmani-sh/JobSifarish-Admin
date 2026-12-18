package com.jobSifarish.payment.report;

import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.report.dto.AmountCount;
import com.jobSifarish.payment.report.dto.PeriodTotalsDTO;

import java.util.function.Function;

/** Adds up the money that moved in one period (or one chart bucket). */
final class PeriodTotals {

    private long receivedCount, refundedCount, payoutCount, commissionCount, feeCount, penaltyCount;
    private double received, refunded, payouts, commission, fees, penalties, gatewayCollected, gatewayActual;

    /**
     * Adds each event of the payment to the totals for the day it happened. {@code bucketFor} returns the
     * totals for a moment, or null when that moment is outside the report.
     */
    static void distribute(PaymentDO p, Function<Long, PeriodTotals> bucketFor) {
        if (PaymentFigures.isPaid(p)) {
            PeriodTotals t = bucketFor.apply(p.getPaymentTime());
            if (t != null) {
                t.receivedCount++;
                t.received += PaymentFigures.gross(p);
                t.gatewayCollected += PaymentFigures.gatewayCharge(p);
                Double actual = PaymentFigures.gatewayActual(p);
                if (actual != null) t.gatewayActual += actual;
            }
        }
        Long refundAt = PaymentFigures.refundDoneAt(p);
        if (refundAt != null) {
            PeriodTotals t = bucketFor.apply(refundAt);
            if (t != null) {
                t.refundedCount++;
                t.refunded += PaymentFigures.refundAmount(p);
            }
        }
        Long payoutAt = PaymentFigures.disbursedAt(p);
        if (payoutAt != null) {
            PeriodTotals t = bucketFor.apply(payoutAt);
            if (t != null) {
                t.payoutCount++;
                t.payouts += PaymentFigures.net(p);
                double c = PaymentFigures.commission(p);
                if (c > 0) {
                    t.commissionCount++;
                    t.commission += c;
                }
            }
        }
        double fee = PaymentFigures.learnerCancellationFee(p);
        Long feeAt = fee > 0 ? PaymentFigures.learnerCancellationFeeAt(p) : null;
        if (feeAt != null) {
            PeriodTotals t = bucketFor.apply(feeAt);
            if (t != null) {
                t.feeCount++;
                t.fees += fee;
            }
        }
        double penalty = PaymentFigures.mentorPenalty(p);
        Long penaltyAt = penalty > 0 ? PaymentFigures.mentorPenaltyAt(p) : null;
        if (penaltyAt != null) {
            PeriodTotals t = bucketFor.apply(penaltyAt);
            if (t != null) {
                t.penaltyCount++;
                t.penalties += penalty;
            }
        }
    }

    void add(PeriodTotals other) {
        receivedCount += other.receivedCount;
        refundedCount += other.refundedCount;
        payoutCount += other.payoutCount;
        commissionCount += other.commissionCount;
        feeCount += other.feeCount;
        penaltyCount += other.penaltyCount;
        received += other.received;
        refunded += other.refunded;
        payouts += other.payouts;
        commission += other.commission;
        fees += other.fees;
        penalties += other.penalties;
        gatewayCollected += other.gatewayCollected;
        gatewayActual += other.gatewayActual;
    }

    /** Nothing counted (the payment was touched in the period, but nothing finished in it). */
    boolean isEmpty() {
        return receivedCount == 0 && refundedCount == 0 && payoutCount == 0 && feeCount == 0 && penaltyCount == 0;
    }

    long receivedCount() { return receivedCount; }
    double received() { return Money.round(received); }
    long refundedCount() { return refundedCount; }
    double refunded() { return Money.round(refunded); }
    long payoutCount() { return payoutCount; }
    double payouts() { return Money.round(payouts); }
    double commission() { return Money.round(commission); }
    double fees() { return Money.round(fees); }
    double penalties() { return Money.round(penalties); }

    PeriodTotalsDTO toDTO() {
        return new PeriodTotalsDTO(
                new AmountCount(receivedCount, Money.round(received)),
                new AmountCount(refundedCount, Money.round(refunded)),
                Money.round(received - refunded),
                new AmountCount(payoutCount, Money.round(payouts)),
                new AmountCount(commissionCount, Money.round(commission)),
                new AmountCount(feeCount, Money.round(fees)),
                new AmountCount(penaltyCount, Money.round(penalties)),
                Money.round(commission + fees + penalties),
                Money.round(gatewayCollected),
                Money.round(gatewayActual));
    }
}
