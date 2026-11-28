package com.jobSifarish.session.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.util.HashIdUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SessionCardDTO {

    private String sessionId;
    private String topic;
    private String agenda;
    private Long startTime;
    private Long endTime;
    private Integer durationMinutes;
    private Double ratePerMinute;
    private Double totalAmount;
    private Double feeAmount;
    private String currency;
    private SessionStatus status;
    private String paymentStatus;
    private String meetingUrl;
    private String redirectUrl;
    private boolean isSelf;

    private String providerUserId;
    private String providerFullName;
    private String providerProfilePictureUrl;

    private String learnerUserId;
    private String learnerFullName;
    private String learnerProfilePictureUrl;

    public static SessionCardDTO fromEntity(LiveSessionDO entity, Long currentUserId) {
        if (entity == null) {
            return null;
        }

        boolean isProvider = currentUserId != null && entity.getProvider() != null && currentUserId.equals(entity.getProvider().getUserId());
        boolean isLearner = currentUserId != null && entity.getLearner() != null && currentUserId.equals(entity.getLearner().getUserId());
        boolean isInitiator = currentUserId != null && entity.getCreatedBy() != null && currentUserId.equals(entity.getCreatedBy().getUserId());

        boolean isConfirmedOrCompleted = entity.getStatus() == SessionStatus.CONFIRMED || entity.getStatus() == SessionStatus.COMPLETED;
        boolean paid = isConfirmedOrCompleted || entity.getPayment() != null;
        String paymentStatusStr = paid ? "PAID" : "UNPAID";

        // Security rule: Google Meet URL is strictly hidden/null for unpaid learners/attendees
        // Only visible if requester is provider/host OR session is PAID
        String visibleUrl = (isProvider || paid) ? entity.getMeetingUrl() : null;

        String encodedSessionId = HashIdUtil.encode(entity.getSessionId());

        return SessionCardDTO.builder()
                .sessionId(encodedSessionId)
                .topic(entity.getTopic())
                .agenda(entity.getAgenda())
                .startTime(entity.getScheduledStartTime())
                .endTime(entity.getScheduledEndTime())
                .durationMinutes(entity.getDurationMinutes())
                .ratePerMinute(entity.getRatePerMinute())
                .totalAmount(entity.getTotalAmount())
                .feeAmount(entity.getTotalAmount())
                .currency(entity.getCurrency() != null ? entity.getCurrency() : "INR")
                .status(entity.getStatus() != null ? entity.getStatus() : SessionStatus.REQUESTED)
                .paymentStatus(paymentStatusStr)
                .meetingUrl(visibleUrl)
                .redirectUrl("/sessions/" + encodedSessionId)
                .isSelf(isInitiator)
                .providerUserId(entity.getProvider() != null ? HashIdUtil.encode(entity.getProvider().getUserId()) : null)
                .providerFullName(entity.getProvider() != null ? entity.getProvider().getFullName() : null)
                .providerProfilePictureUrl(entity.getProvider() != null ? entity.getProvider().getProfileImageUrl() : null)
                .learnerUserId(entity.getLearner() != null ? HashIdUtil.encode(entity.getLearner().getUserId()) : null)
                .learnerFullName(entity.getLearner() != null ? entity.getLearner().getFullName() : null)
                .learnerProfilePictureUrl(entity.getLearner() != null ? entity.getLearner().getProfileImageUrl() : null)
                .build();
    }
}
