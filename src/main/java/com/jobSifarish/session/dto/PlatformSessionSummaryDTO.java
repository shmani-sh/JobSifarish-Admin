package com.jobSifarish.session.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Platform consultation session summary item for admin console")
public class PlatformSessionSummaryDTO {

    private String sessionId;
    private String topic;
    private String status; // REQUESTED, SCHEDULED, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED, DISPUTED
    private Long scheduledStartTime;
    private Long scheduledEndTime;
    private int durationMinutes;
    private String meetingUrl;
    private Double amount;
    private String paymentStatus;

    // Mentor
    private String mentorUserId;
    private String mentorName;
    private String mentorEmail;

    // Learner
    private String learnerUserId;
    private String learnerName;
    private String learnerEmail;

    // Rating
    private Double ratingValue;
    private String reviewComment;
}