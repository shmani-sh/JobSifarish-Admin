package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MentorDueItemDTO {

    private String mentorUserId;
    private Long numericId;
    private String fullName;
    private String email;
    private Double pendingDuesAmount;
    private Long bookingCooldownUntil;
    private boolean cooldownActive;

    public static MentorDueItemDTO from(UserDO user, long now) {
        boolean activeCooldown = user.getBookingCooldownUntil() != null && user.getBookingCooldownUntil() > now;
        return MentorDueItemDTO.builder()
                .mentorUserId(HashIdUtil.encode(user.getUserId()))
                .numericId(user.getUserId())
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .pendingDuesAmount(user.getPendingDuesAmount() != null ? user.getPendingDuesAmount() : 0.0)
                .bookingCooldownUntil(user.getBookingCooldownUntil())
                .cooldownActive(activeCooldown)
                .build();
    }
}
