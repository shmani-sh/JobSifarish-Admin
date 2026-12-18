package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Money that moved within a period. Each figure counts on the day it happened: a payment on the day the
 * learner paid, a refund on the day it was completed, a payout on the day an admin released it.
 */
@Schema(description = "Money that moved within the period; each figure counts on the day it happened")
public record PeriodTotalsDTO(
        @Schema(description = "Learner payments received (payment date)") AmountCount received,
        @Schema(description = "Refunds completed (refund date)") AmountCount refunded,
        @Schema(description = "received minus refunded") double netReceived,
        @Schema(description = "Payouts released to mentors (release date)") AmountCount paidToMentors,
        @Schema(description = "Our commission on the payouts released in the period") AmountCount commissionEarned,
        @Schema(description = "Fees kept when a learner cancelled") AmountCount cancellationFeesKept,
        @Schema(description = "Penalties charged to mentors who cancelled or did not show up (collected through mentor dues)") AmountCount mentorPenalties,
        @Schema(description = "commissionEarned + cancellationFeesKept + mentorPenalties") double platformEarnings,
        @Schema(description = "Gateway charge collected from learners on the payments received") double gatewayFeesCollected,
        @Schema(description = "Fee + tax the gateway really charged on those payments (where known)") double gatewayFeesActual) {
}
