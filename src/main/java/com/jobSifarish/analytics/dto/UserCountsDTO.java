package com.jobSifarish.analytics.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(description = "How many users match the filters, split by activity, account state, type and membership length")
public record UserCountsDTO(
        long total,
        @Schema(description = "Seen in the last activeWithinDays days") long active,
        @Schema(description = "Not seen in the last activeWithinDays days (includes neverReturned)") long inactive,
        @Schema(description = "Never seen more than 24 hours after signing up") long neverReturned,
        int activeWithinDays,
        long blocked,
        long deleted,
        @Schema(description = "Verified mentors") long mentors,
        @Schema(description = "Everyone else") long learners,
        long emailVerified,
        long googleAccounts,
        @Schema(description = "Made at least one successful payment") long paid,
        @Schema(description = "Booked at least one session as a learner") long bookedSession,
        @Schema(description = "Membership length: UNDER_1_MONTH, 1_TO_3_MONTHS, 3_TO_6_MONTHS, 6_TO_12_MONTHS, OVER_1_YEAR") Map<String, Long> memberFor) {
}
