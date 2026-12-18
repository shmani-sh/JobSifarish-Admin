package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One mentor in the mentor-wise report. Amounts are for the period unless marked 'now'.")
public record MentorEarningsRowDTO(
        String mentorUserId,
        String name,
        String email,
        @Schema(description = "Paid sessions in the period") long paidSessions,
        @Schema(description = "What learners paid for them") double learnersPaid,
        double refunded,
        double commissionEarned,
        double cancellationFeesKept,
        double mentorPenalties,
        @Schema(description = "Payouts released to this mentor in the period") double paidToMentor,
        long payoutsReleased,
        @Schema(description = "Now: mentor share waiting to be released") double awaitingPayoutNow,
        @Schema(description = "Now: paid for this mentor's upcoming sessions") double heldForUpcomingSessionsNow,
        @Schema(description = "Now: dues the mentor owes the platform") double pendingDuesNow) {
}
