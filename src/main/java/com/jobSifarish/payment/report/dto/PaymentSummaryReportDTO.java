package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

@Schema(description = "Payment totals for one period")
public record PaymentSummaryReportDTO(
        PeriodInfo period,
        @Schema(description = "Outcome filter used; empty = all payments") List<String> outcomes,
        PeriodTotalsDTO totals,
        @Schema(description = "Payments made in the period, by what has happened to them so far (one payment can be in "
                + "more than one: a refunded learner cancellation is in CANCELLED_BY_LEARNER and REFUNDED). Amount = what the learner paid.")
        Map<String, AmountCount> byOutcome) {
}
