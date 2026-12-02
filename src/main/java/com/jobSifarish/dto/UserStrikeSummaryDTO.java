package com.jobSifarish.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.payment.entity.CancellationStrikeLogDO;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserStrikeSummaryDTO {

    private String userId;
    private String fullName;
    private String email;
    private Long bookingCooldownUntil;
    private boolean cooldownActive;
    private int strikesLast30Days;
    private long totalStrikes;
    private List<StrikeItem> strikes;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StrikeItem {
        private Long id;
        private Long sessionId;
        private String actorRole;
        private String strikeReason;
        private Integer strikeWeight;
        private Double penaltyAmount;
        private String actionTaken;
        private Long createdAt;

        public static StrikeItem from(CancellationStrikeLogDO s) {
            return StrikeItem.builder()
                    .id(s.getId())
                    .sessionId(s.getSessionId())
                    .actorRole(s.getActorRole())
                    .strikeReason(s.getStrikeReason())
                    .strikeWeight(s.getStrikeWeight())
                    .penaltyAmount(s.getPenaltyAmount())
                    .actionTaken(s.getActionTaken())
                    .createdAt(s.getCreatedAt())
                    .build();
        }
    }
}
