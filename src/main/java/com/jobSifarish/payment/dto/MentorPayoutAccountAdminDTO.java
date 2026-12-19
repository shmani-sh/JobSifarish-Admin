package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MentorPayoutAccountAdminDTO {

    private Long id;
    private String mentorUserId;
    private String mentorName;
    private String mentorEmail;
    private String accountHolderName;
    private String payoutMode;
    private String maskedAccountNumber;
    private String ifscCode;
    /** Bank of the IFSC from a built-in list of well-known banks; null when the bank is not in it. */
    private String bankName;
    private String upiId;
    private String maskedPanNumber;
    private String verificationStatus;
    private Boolean isPrimary;
    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // private String razorpayContactId;
    // private String razorpayFundAccountId;
    // private String paytmBeneficiaryId;
    private Long createdAt;
    private Long updatedAt;

    public static MentorPayoutAccountAdminDTO from(MentorPayoutAccountDO a) {
        return MentorPayoutAccountAdminDTO.builder()
                .id(a.getId())
                .mentorUserId(a.getUser() != null ? HashIdUtil.encode(a.getUser().getUserId()) : null)
                .mentorName(a.getUser() != null ? a.getUser().getFullName() : null)
                .mentorEmail(a.getUser() != null ? a.getUser().getEmailAddress() : null)
                .accountHolderName(a.getAccountHolderName())
                .payoutMode(a.getPayoutMode())
                .maskedAccountNumber(a.getMaskedAccountNumber())
                .ifscCode(a.getIfscCode())
                .bankName(com.jobSifarish.payment.util.IfscBanks.bankName(a.getIfscCode()))
                .upiId(a.effectiveUpiId())
                .maskedPanNumber(maskPan(a.effectivePanNumber()))
                .verificationStatus(a.getVerificationStatus())
                .isPrimary(a.isPrimary())
                // .razorpayContactId(a.getRazorpayContactId())
                // .razorpayFundAccountId(a.getRazorpayFundAccountId())
                // .paytmBeneficiaryId(a.getPaytmBeneficiaryId())
                .createdAt(a.getCreatedAt())
                .updatedAt(a.getUpdatedAt())
                .build();
    }

    private static String maskPan(String pan) {
        if (pan == null || pan.isBlank()) return null;
        String trimmed = pan.trim();
        if (trimmed.length() <= 4) return "****";
        return trimmed.substring(0, 2) + "*****" + trimmed.substring(trimmed.length() - 2);
    }
}
