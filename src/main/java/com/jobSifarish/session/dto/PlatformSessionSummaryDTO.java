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
    @Schema(description = "REQUESTED, ACCEPTED, REJECTED, CONFIRMED, RESCHEDULE_REQUESTED, COMPLETED, CANCELLED, EXPIRED")
    private String status;
    private Long scheduledStartTime;
    private Long scheduledEndTime;
    private Long originalScheduledStartTime;
    private Integer rescheduleCount;
    private int durationMinutes;
    private String meetingUrl;
    private Double amount;
    private Double sessionBaseAmount;
    private Double learnerGatewayCharge;
    private String paymentGateway;
    private String paymentStatus;
    private Long paymentId;
    @Schema(description = "Escrow state of the session payment (HELD_IN_ESCROW, PAYOUT_HOLD, DISPUTED_ON_HOLD, REFUNDED, DISBURSED...)")
    private String escrowStatus;
    @Schema(description = "NONE, RAISED, RESOLVED, RESOLVED_REFUNDED")
    private String disputeStatus;
    private boolean disputed;
    private String cancellationReason;
    private Long cancelledByUserId;
    private Long cancelledAt;
    private Double effectiveCancelPenaltyPct;
    private Long mentorJoinedAt;
    private Long learnerJoinedAt;

    // Mentor details
    private String mentorUserId;
    private String mentorName;
    private String mentorEmail;

    // Learner details
    private String learnerUserId;
    private String learnerName;
    private String learnerEmail;

    // Feedback
    private Double ratingValue;
    private String reviewComment;
}
