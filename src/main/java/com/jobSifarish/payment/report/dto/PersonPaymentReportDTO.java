package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/** One mentor's or one learner's payment summary. Their payments: /reports/mentors/{id}/transactions. */
@Schema(description = "One mentor's or learner's payment summary for the period, plus what is waiting now")
public record PersonPaymentReportDTO(
        @Schema(description = "MENTOR or LEARNER") String role,
        String userId,
        String name,
        String email,
        PeriodInfo period,
        @Schema(description = "Outcome filter used; empty = all payments") List<String> outcomes,
        PeriodTotalsDTO totals,
        @Schema(description = "Their payments made in the period, by outcome (see the summary report)") Map<String, AmountCount> byOutcome,
        CurrentMoneyDTO now,
        @Schema(description = "Mentors only: dues owed to the platform now") Double pendingDuesNow) {
}
