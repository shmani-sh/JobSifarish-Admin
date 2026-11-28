package com.jobSifarish.session.dto;

import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionItemDTO {

    private String sessionId;
    private SessionUserDTO provider;
    private SessionUserDTO learner;
    private String topic;
    private String agenda;
    private Long scheduledStartTime;
    private Long scheduledEndTime;
    private int durationMinutes;
    private Double ratePerMinute;
    private Double discountPercentage;
    private Double totalAmount;
    private String currency;
    private SessionStatus status;
    private String meetingUrl;
    private boolean isPaid;
    private String cancellationReason;
    private Long createdAt;
    private String role;
    private boolean canJoin;
    private boolean canPay;
    private boolean canAccept;
    private boolean canCancel;

    // Reschedule Details
    private Long rescheduledStartTime;
    private String rescheduleReason;
    private String rescheduleRequestedByUserId;
    private boolean canReschedule;
    private boolean canRespondReschedule;

    // Post-Meeting Review Details
    private Double ratingValue;
    private String reviewComment;
    private Long reviewedAt;
    private boolean canReview;

    // Attached Payment Details
    private SessionPaymentDTO paymentDetails;

    public static SessionItemDTO fromEntity(LiveSessionDO entity, Long currentUserId) {
        if (entity == null) {
            return null;
        }

        boolean isProvider = currentUserId != null && entity.getProvider() != null && currentUserId.equals(entity.getProvider().getUserId());
        boolean isLearner = currentUserId != null && entity.getLearner() != null && currentUserId.equals(entity.getLearner().getUserId());
        String roleStr = isProvider ? "PROVIDER" : (isLearner ? "LEARNER" : "VIEWER");

        boolean isConfirmedOrCompleted = entity.getStatus() == SessionStatus.CONFIRMED || entity.getStatus() == SessionStatus.COMPLETED;
        boolean paid = isConfirmedOrCompleted || entity.getPayment() != null;

        // Security: Google Meet URL is strictly masked/null until payment is confirmed!
        String meetUrl = isConfirmedOrCompleted ? entity.getMeetingUrl() : null;

        boolean canPayAction = (entity.getStatus() == SessionStatus.ACCEPTED) && isLearner;
        boolean canAcceptAction = (entity.getStatus() == SessionStatus.REQUESTED) && isProvider;
        boolean canCancelAction = (entity.getStatus() == SessionStatus.REQUESTED || entity.getStatus() == SessionStatus.ACCEPTED);
        boolean canJoinAction = isConfirmedOrCompleted && meetUrl != null && !meetUrl.isBlank();
        boolean canReviewAction = (entity.getStatus() == SessionStatus.COMPLETED) && isLearner && (entity.getRatingValue() == null);

        boolean canRescheduleAction = (entity.getStatus() == SessionStatus.ACCEPTED || entity.getStatus() == SessionStatus.CONFIRMED) && (isProvider || isLearner);
        boolean canRespondRescheduleAction = (entity.getStatus() == SessionStatus.RESCHEDULE_REQUESTED)
                && (isProvider || isLearner)
                && (entity.getRescheduleRequestedBy() != null && !entity.getRescheduleRequestedBy().getUserId().equals(currentUserId));

        String requesterHashId = entity.getRescheduleRequestedBy() != null ? HashIdUtil.encode(entity.getRescheduleRequestedBy().getUserId()) : null;

        return SessionItemDTO.builder()
                .sessionId(HashIdUtil.encode(entity.getSessionId()))
                .provider(SessionUserDTO.fromEntity(entity.getProvider()))
                .learner(SessionUserDTO.fromEntity(entity.getLearner()))
                .topic(entity.getTopic())
                .agenda(entity.getAgenda())
                .scheduledStartTime(entity.getScheduledStartTime())
                .scheduledEndTime(entity.getScheduledEndTime())
                .durationMinutes(entity.getDurationMinutes())
                .ratePerMinute(entity.getRatePerMinute())
                .discountPercentage(entity.getDiscountPercentage())
                .totalAmount(entity.getTotalAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .meetingUrl(meetUrl)
                .isPaid(paid)
                .cancellationReason(entity.getCancellationReason())
                .createdAt(entity.getCreatedAt())
                .role(roleStr)
                .canJoin(canJoinAction)
                .canPay(canPayAction)
                .canAccept(canAcceptAction)
                .canCancel(canCancelAction)
                .rescheduledStartTime(entity.getRescheduledStartTime())
                .rescheduleReason(entity.getRescheduleReason())
                .rescheduleRequestedByUserId(requesterHashId)
                .canReschedule(canRescheduleAction)
                .canRespondReschedule(canRespondRescheduleAction)
                .ratingValue(entity.getRatingValue())
                .reviewComment(entity.getReviewComment())
                .reviewedAt(entity.getReviewedAt())
                .canReview(canReviewAction)
                .paymentDetails(SessionPaymentDTO.fromSession(entity))
                .build();
    }
}
