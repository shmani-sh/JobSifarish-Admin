package com.jobSifarish.payment.entity;

import com.jobSifarish.payment.util.PayoutSecretConverter;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "mentor_payout_accounts", indexes = {
        @Index(name = "idx_mpa_user", columnList = "user_id"),
        @Index(name = "idx_mpa_status", columnList = "verification_status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MentorPayoutAccountDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserDO user;

    @Column(name = "account_holder_name", nullable = false, length = 200)
    private String accountHolderName;

    @Column(name = "payout_mode", nullable = false, length = 30)
    private String payoutMode; // "BANK_ACCOUNT", "UPI"

    @Column(name = "bank_account_number_encrypted", length = 500)
    private String bankAccountNumberEncrypted;

    @Column(name = "masked_account_number", length = 50)
    private String maskedAccountNumber;

    @Column(name = "ifsc_code", length = 20)
    private String ifscCode;

    /** Encrypted in the database (PayoutSecretConverter); plain in memory. */
    @Convert(converter = PayoutSecretConverter.class)
    @Column(name = "upi_id_enc", length = 600)
    private String upiId;

    /** Encrypted in the database (PayoutSecretConverter); plain in memory. */
    @Convert(converter = PayoutSecretConverter.class)
    @Column(name = "pan_number_enc", length = 200)
    private String panNumber;

    /** Legacy plain-text columns populated before encryption rollout. */
    @Column(name = "upi_id", length = 150)
    private String legacyUpiId;

    @Column(name = "pan_number", length = 20)
    private String legacyPanNumber;

    @Column(name = "razorpay_contact_id", length = 100)
    private String razorpayContactId;

    @Column(name = "razorpay_fund_account_id", length = 100)
    private String razorpayFundAccountId;

    @Column(name = "paytm_beneficiary_id", length = 100)
    private String paytmBeneficiaryId;

    @Builder.Default
    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "PENDING"; // "PENDING", "VERIFIED", "FAILED"

    /** Name the bank returned for this account during validation. Never shown to the mentor. */
    @Column(name = "bank_registered_name", length = 200)
    private String bankRegisteredName;

    @Column(name = "validation_id", length = 100)
    private String validationId;

    @Column(name = "verification_note", length = 300)
    private String verificationNote;

    @Column(name = "verified_at")
    private Long verifiedAt;

    @Column(name = "payouts_allowed_after")
    private Long payoutsAllowedAfter;

    @Builder.Default
    @Column(name = "is_primary", nullable = false)
    private boolean isPrimary = true;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    public String effectiveUpiId() {
        return (upiId != null && !upiId.isBlank()) ? upiId : legacyUpiId;
    }

    public String effectivePanNumber() {
        return (panNumber != null && !panNumber.isBlank()) ? panNumber : legacyPanNumber;
    }
}
