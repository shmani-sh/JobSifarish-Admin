package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.payment.entity.MentorWalletLedgerDO;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MentorWalletSummaryDTO {

    private String mentorUserId;
    private String mentorFullName;
    private String mentorEmail;
    private Double pendingDuesAmount;
    private Long bookingCooldownUntil;
    private boolean cooldownActive;
    private String payoutAccountVerificationStatus;
    private List<LedgerItem> ledgerEntries;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LedgerItem {
        private Long id;
        private Long sessionId;
        private Long paymentId;
        private String entryType;
        private Double signedAmount;
        private String description;
        private boolean settled;
        private Long createdAt;
        private Long settledAt;

        public static LedgerItem from(MentorWalletLedgerDO e) {
            return LedgerItem.builder()
                    .id(e.getId())
                    .sessionId(e.getSessionId())
                    .paymentId(e.getPaymentId())
                    .entryType(e.getEntryType())
                    .signedAmount(e.getSignedAmount())
                    .description(e.getDescription())
                    .settled(e.isSettled())
                    .createdAt(e.getCreatedAt())
                    .settledAt(e.getSettledAt())
                    .build();
        }
    }
}
