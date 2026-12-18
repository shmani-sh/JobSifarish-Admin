package com.jobSifarish.analytics.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One user's time on the site in the period")
public record UserUsageRowDTO(
        String userId,
        Long numericId,
        String fullName,
        String email,
        boolean mentor,
        long minutes,
        @Schema(example = "4 h 20 min") String time,
        long daysActive,
        double avgMinutesPerActiveDay,
        Long firstSeenAt,
        Long lastActiveAt,
        Long joinedAt,
        String memberFor) {
}
