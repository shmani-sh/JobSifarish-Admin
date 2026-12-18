package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Payment totals per day, week, month or year, oldest first; empty ones are included with zeros")
public record EarningsTrendDTO(
        PeriodInfo period,
        String groupBy,
        @Schema(description = "Outcome filter used; empty = all payments") List<String> outcomes,
        @Schema(description = "Set when the chart is for one mentor or learner") String userId,
        List<Bucket> buckets,
        PeriodTotalsDTO total) {

    @Schema(description = "One day, week (Monday to Sunday), month or year; first and last are cut to the period")
    public record Bucket(String label, String from, String to, PeriodTotalsDTO totals) {
    }
}
