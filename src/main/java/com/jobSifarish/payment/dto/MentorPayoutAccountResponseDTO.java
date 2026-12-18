package com.jobSifarish.payment.dto;

import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MentorPayoutAccountResponseDTO {

    private Long id;
    private String accountHolderName;
    private String payoutMode;
    private String maskedAccountNumber;
    private String ifscCode;
    private String maskedUpiId;
    private String maskedPanNumber;
    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // private String razorpayContactId;
    // private String razorpayFundAccountId;
    // private String paytmBeneficiaryId;
    private String verificationStatus;
    private String verificationNote;
    private Long payoutsAllowedAfter;
    private boolean isPrimary;
    private Long createdAt;
    private Long updatedAt;

    public static MentorPayoutAccountResponseDTO fromEntity(MentorPayoutAccountDO entity) {
        if (entity == null) {
            return null;
        }
        return MentorPayoutAccountResponseDTO.builder()
                .id(entity.getId())
                .accountHolderName(entity.getAccountHolderName())
                .payoutMode(entity.getPayoutMode())
                .maskedAccountNumber(entity.getMaskedAccountNumber())
                .ifscCode(entity.getIfscCode())
                .maskedUpiId(PayoutAccountCryptoUtil.maskUpi(entity.effectiveUpiId()))
                .maskedPanNumber(PayoutAccountCryptoUtil.maskPan(entity.effectivePanNumber()))
                // .razorpayContactId(entity.getRazorpayContactId())
                // .razorpayFundAccountId(entity.getRazorpayFundAccountId())
                // .paytmBeneficiaryId(entity.getPaytmBeneficiaryId())
                .verificationStatus(entity.getVerificationStatus())
                .verificationNote(entity.getVerificationNote())
                .payoutsAllowedAfter(entity.getPayoutsAllowedAfter())
                .isPrimary(entity.isPrimary())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
