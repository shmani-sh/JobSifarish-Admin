package com.jobSifarish.session.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleSessionRequest {

    /**
     * Recipient user ID (the session taker / mentee / learner).
     */
    @NotBlank(message = "Recipient user ID is required")
    private String recipientUserId;

    @NotBlank(message = "Session topic is required")
    private String topic;

    private String agenda;

    @NotNull(message = "Start time is required")
    private Long startTime;

    @NotNull(message = "End time is required")
    private Long endTime;

    @DecimalMin(value = "0.0", message = "Fee amount cannot be negative")
    private Double feeAmount;

    private String currency;

    private String meetingUrl;
}
