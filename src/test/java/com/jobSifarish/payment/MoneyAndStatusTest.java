package com.jobSifarish.payment;

import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyAndStatusTest {

    @Test
    void moneyIsExactToThePaise() {
        assertThat(Money.toPaise(0.1 + 0.2)).isEqualTo(30L);          // 0.30000000000000004 -> 30 paise
        assertThat(Money.toPaise(1499.995)).isEqualTo(150000L);       // half-up
        assertThat(Money.fromPaise(149999L)).isEqualTo(1499.99);
        assertThat(Money.commission(999.99, 10.0)).isEqualTo(100.0);  // 99.999 -> 100.00
        assertThat(Money.subtract(999.99, 100.0)).isEqualTo(899.99);
        assertThat(Money.subtract(10.0, 20.0)).isEqualTo(0.0);        // never negative
    }

    @Test
    void escrowStatusReadsTheExactStringsTheUserAppWrites() {
        assertThat(EscrowStatus.fromDb(null)).isEqualTo(EscrowStatus.HELD_IN_ESCROW);
        assertThat(EscrowStatus.fromDb("HELD_IN_ESCROW")).isEqualTo(EscrowStatus.HELD_IN_ESCROW);
        assertThat(EscrowStatus.fromDb("SESSION_COMPLETED_PAYMENT_PROCESSING")).isEqualTo(EscrowStatus.PAYOUT_HOLD);
        assertThat(EscrowStatus.fromDb("PAYMENT_RECEIVED")).isEqualTo(EscrowStatus.DISBURSED);
        assertThat(EscrowStatus.fromDb("Completed")).isEqualTo(EscrowStatus.DISBURSED);
        assertThat(EscrowStatus.fromDb("REFUNDED_TO_LEARNER")).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(EscrowStatus.fromDb("PENDING")).isEqualTo(EscrowStatus.PENDING);
        assertThat(EscrowStatus.fromDb("FAILED")).isEqualTo(EscrowStatus.FAILED);
        assertThat(EscrowStatus.fromDb("EXPIRED")).isEqualTo(EscrowStatus.EXPIRED);
        assertThat(EscrowStatus.fromDb("CANCEL_COMPENSATION_PROCESSING")).isEqualTo(EscrowStatus.CANCEL_COMPENSATION_PROCESSING);
        assertThat(EscrowStatus.fromDb("PAYOUT_INITIATED")).isEqualTo(EscrowStatus.PAYOUT_INITIATED);
        assertThat(EscrowStatus.fromDb("PAYOUT_FAILED")).isEqualTo(EscrowStatus.PAYOUT_FAILED);
        assertThat(EscrowStatus.fromDb("PAYOUT_REVERSED")).isEqualTo(EscrowStatus.PAYOUT_REVERSED);
        assertThat(EscrowStatus.fromDb("REFUND_INITIATED")).isEqualTo(EscrowStatus.REFUND_PENDING);
        assertThat(EscrowStatus.fromDb("something-new")).isEqualTo(EscrowStatus.UNKNOWN);
        assertThat(EscrowStatus.PAYOUT_HOLD.dbValue()).isEqualTo("SESSION_COMPLETED_PAYMENT_PROCESSING");

        assertThat(EscrowStatus.PAYOUT_HOLD.isPayoutEligible()).isTrue();
        assertThat(EscrowStatus.CANCEL_COMPENSATION_PROCESSING.isPayoutEligible()).isTrue();
        assertThat(EscrowStatus.PAYOUT_FAILED.isPayoutEligible()).isTrue();
        assertThat(EscrowStatus.PAYOUT_REVERSED.isPayoutEligible()).isTrue();
        assertThat(EscrowStatus.HELD_IN_ESCROW.isPayoutEligible()).isFalse();
        assertThat(EscrowStatus.DISBURSED.isPayoutEligible()).isFalse();
    }

    @Test
    void onlyMoneyStillHeldIsRefundable() {
        assertThat(EscrowStatus.HELD_IN_ESCROW.isRefundable()).isTrue();
        assertThat(EscrowStatus.DISPUTED_ON_HOLD.isRefundable()).isTrue();
        assertThat(EscrowStatus.REFUND_FAILED.isRefundable()).isTrue();
        assertThat(EscrowStatus.DISBURSED.isRefundable()).isFalse();
        assertThat(EscrowStatus.REFUND_PENDING.isRefundable()).isFalse();
        assertThat(EscrowStatus.REFUNDED.isRefundable()).isFalse();
    }

    @Test
    void disputeStatusDefaultsToNone() {
        assertThat(DisputeStatus.fromDb(null)).isEqualTo(DisputeStatus.NONE);
        assertThat(DisputeStatus.fromDb("raised")).isEqualTo(DisputeStatus.RAISED);
        assertThat(DisputeStatus.fromDb("garbage")).isEqualTo(DisputeStatus.NONE);
    }
}
