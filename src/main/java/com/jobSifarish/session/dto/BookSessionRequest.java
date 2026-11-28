package com.jobSifarish.session.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookSessionRequest {

    /**
     * Target user ID (the session taker / mentee / learner).
     */
    private String learnerUserId;

    /**
     * Target user email (optional alternate to learnerUserId).
     */
    private String targetLearnerEmail;

    /**
     * Backward-compatibility alias for target user ID.
     */
    private String providerUserId;

    @NotNull(message = "Scheduled start time is required")
    private Long scheduledStartTime;

    @NotNull(message = "Duration in minutes is required")
    @Min(value = 15, message = "Session duration must be at least 15 minutes")
    @Max(value = 180, message = "Session duration cannot exceed 180 minutes")
    private Integer durationMinutes;

    @NotBlank(message = "Topic is required")
    @Size(max = 200, message = "Topic cannot exceed 200 characters")
    private String topic;

    @Size(max = 2000, message = "Agenda cannot exceed 2000 characters")
    private String agenda;

    @DecimalMin(value = "0.0", message = "Negotiated rate cannot be negative")
    private Double negotiatedRatePerMinute;

    @DecimalMin(value = "0.0", message = "Negotiated discount cannot be negative")
    @DecimalMax(value = "100.0", message = "Negotiated discount cannot exceed 100%")
    private Double negotiatedDiscountPercentage;

    public String resolveTargetLearnerUserId() {
        if (learnerUserId != null && !learnerUserId.isBlank()) {
            return learnerUserId;
        }
        return providerUserId;
    }
}
