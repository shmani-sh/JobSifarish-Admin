package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One learner in the learner-wise report. Amounts are for the period unless marked 'now'.")
public record LearnerSpendRowDTO(
        String learnerUserId,
        String name,
        String email,
        long payments,
        double paid,
        long refunds,
        double refunded,
        @Schema(description = "paid minus refunded") double netSpent,
        @Schema(description = "Paid sessions this learner cancelled") long cancelledByLearner,
        @Schema(description = "Now: paid for upcoming sessions") double heldForUpcomingSessionsNow) {
}
