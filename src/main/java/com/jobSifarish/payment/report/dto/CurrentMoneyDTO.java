package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Money that is waiting right now, whatever period was asked for. */
@Schema(description = "Money waiting right now (not tied to the period)")
public record CurrentMoneyDTO(
        @Schema(description = "Paid for sessions that have not happened yet (gross)") AmountCount heldForUpcomingSessions,
        @Schema(description = "Mentor share of finished sessions waiting to be released (net)") AmountCount awaitingPayout,
        @Schema(description = "Payments on hold because of a dispute (gross)") AmountCount disputed,
        @Schema(description = "Refunds started but not completed, or failed") AmountCount refundsInProgress) {
}
