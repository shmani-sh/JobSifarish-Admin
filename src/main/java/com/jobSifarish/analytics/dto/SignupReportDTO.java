package com.jobSifarish.analytics.dto;

import com.jobSifarish.payment.report.dto.PeriodInfo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

@Schema(description = "New users who joined in the period, as a chart and split by type")
public record SignupReportDTO(
        PeriodInfo period,
        String groupBy,
        long newUsers,
        long emailVerified,
        long googleAccounts,
        @Schema(description = "Of the new users, how many are verified mentors now") long becameMentors,
        @Schema(description = "Of the new users, seen in the last 30 days") long activeNow,
        @Schema(description = "Of the new users, never seen more than 24 hours after signing up") long neverReturned,
        @Schema(description = "Top 10 states (\"Not given\" when empty)") Map<String, Long> byState,
        @Schema(description = "Top 10 cities") Map<String, Long> byCity,
        List<CountBucketDTO> buckets) {
}
