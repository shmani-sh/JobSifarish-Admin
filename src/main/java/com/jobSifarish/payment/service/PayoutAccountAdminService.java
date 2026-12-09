package com.jobSifarish.payment.service;

import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dto.AdminPayoutAccountDTO;
import com.jobSifarish.payment.dto.MentorPayoutAccountResponseDTO;
import com.jobSifarish.payment.dto.PayoutAccountDetailsDTO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import com.jobSifarish.payment.util.PayoutNameMatcher;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.user.entity.UserDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Finance/Admin view of mentor payout accounts.
 *
 * <p>Lists show masked numbers plus the name the bank has on file. Full numbers are shown one account at a
 * time: automatically while the account waits for approval ({@link #viewForApproval}), and after that only
 * with a reason ({@link #reveal}). Each time, an audit entry (who, when, which account, why) is flushed first.
 */
@Slf4j
@Service
public class PayoutAccountAdminService {

    public static final String REVEAL_EVENT = "PAYOUT_ACCOUNT_DETAILS_REVEALED";
    public static final String APPROVAL_VIEW_EVENT = "PAYOUT_ACCOUNT_DETAILS_VIEWED_FOR_APPROVAL";
    static final Set<String> STATUSES = Set.of("PENDING", "VERIFIED", "FAILED");

    private final MentorPayoutAccountDAO accountDAO;
    private final PaymentAuditLogDAO auditLogDAO;
    private final String encryptionKey;

    public PayoutAccountAdminService(
            MentorPayoutAccountDAO accountDAO,
            PaymentAuditLogDAO auditLogDAO,
            @Value("${app.security.payout-encryption-key:}") String encryptionKey) {
        this.accountDAO = accountDAO;
        this.auditLogDAO = auditLogDAO;
        this.encryptionKey = encryptionKey;
    }

    /** PENDING lists the primary accounts waiting for a decision; other statuses list every account. */
    @Transactional(readOnly = true)
    public List<AdminPayoutAccountDTO> list(String status) {
        String wanted = status == null || status.isBlank() ? "PENDING" : status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(wanted)) {
            throw new IllegalArgumentException("status must be one of " + STATUSES);
        }
        List<MentorPayoutAccountDO> accounts = "PENDING".equals(wanted)
                ? accountDAO.findByVerificationStatusAndIsPrimaryTrue(wanted)
                : accountDAO.findByVerificationStatus(wanted);
        return accounts.stream().map(PayoutAccountAdminService::toAdminView).toList();
    }

    public static AdminPayoutAccountDTO toAdminView(MentorPayoutAccountDO account) {
        UserDO mentor = account.getUser();
        String bankName = account.getBankRegisteredName();
        String profileName = mentor != null && mentor.getFullName() != null && !mentor.getFullName().isBlank()
                ? mentor.getFullName()
                : account.getAccountHolderName();
        return AdminPayoutAccountDTO.builder()
                .account(MentorPayoutAccountResponseDTO.fromEntity(account))
                .mentorUserId(mentor != null ? mentor.getUserId() : null)
                .mentorName(mentor != null ? mentor.getFullName() : null)
                .mentorEmail(mentor != null ? mentor.getEmailAddress() : null)
                .bankRegisteredName(bankName)
                .bankNameMatchesProfile(bankName == null || bankName.isBlank() ? null
                        : PayoutNameMatcher.matches(bankName, profileName))
                .verifiedAt(account.getVerifiedAt())
                .build();
    }

    /**
     * One account for the approval screen. While not verified (PENDING or FAILED), includes full unmasked
     * numbers for KYC comparison against the mentor's documents and logs the view. Once VERIFIED, numbers
     * stay masked unless explicitly revealed via {@link #reveal} with a reason.
     */
    @Transactional
    public Optional<AdminPayoutAccountDTO> viewForApproval(Long accountId, AdminActor admin, long now) {
        requireAdmin(admin);
        Optional<MentorPayoutAccountDO> found = accountDAO.findById(accountId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        MentorPayoutAccountDO account = found.get();
        AdminPayoutAccountDTO view = toAdminView(account);
        if (!"VERIFIED".equalsIgnoreCase(account.getVerificationStatus())) {
            view.setFullDetails(auditedDetails(account, admin, APPROVAL_VIEW_EVENT, "review before approval", now));
        }
        return Optional.of(view);
    }

    /**
     * Full bank account number, UPI ID and PAN of one account, at any status. Flushes the audit entry first;
     * returns empty when the account does not exist.
     */
    @Transactional
    public Optional<PayoutAccountDetailsDTO> reveal(Long accountId, AdminActor admin, String reason, long now) {
        requireAdmin(admin);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required");
        }
        return accountDAO.findById(accountId)
                .map(account -> auditedDetails(account, admin, REVEAL_EVENT, reason.trim(), now));
    }

    private static void requireAdmin(AdminActor admin) {
        if (admin == null || admin.adminId() == null) {
            throw new IllegalArgumentException("An admin must be signed in");
        }
    }

    private PayoutAccountDetailsDTO auditedDetails(
            MentorPayoutAccountDO account, AdminActor admin, String event, String reason, long now) {
        UserDO mentor = account.getUser();
        String details = "payoutAccountId=" + account.getId()
                + "; mentorUserId=" + (mentor != null ? mentor.getUserId() : null)
                + "; status=" + account.getVerificationStatus()
                + "; reason=" + reason;
        // Saved (and flushed) before anything is decrypted: no audit entry, no full details.
        auditLogDAO.saveAndFlush(PaymentAuditLogDO.builder()
                .actorUserId(admin.adminId())
                .actorRole(admin.actorRoleOrDefault())
                .eventType(event)
                .details(details.length() > 1000 ? details.substring(0, 1000) : details)
                .createdAt(now)
                .build());
        log.info("Admin {} viewed full payout details of account {} ({})", admin.adminId(), account.getId(), event);

        return PayoutAccountDetailsDTO.builder()
                .accountId(account.getId())
                .mentorUserId(mentor != null ? mentor.getUserId() : null)
                .mentorName(mentor != null ? mentor.getFullName() : null)
                .accountHolderName(account.getAccountHolderName())
                .bankRegisteredName(account.getBankRegisteredName())
                .payoutMode(account.getPayoutMode())
                .bankAccountNumber(decryptBankNumber(account))
                .ifscCode(account.getIfscCode())
                .upiId(account.effectiveUpiId())
                .panNumber(account.effectivePanNumber())
                .revealedAt(now)
                .build();
    }

    private String decryptBankNumber(MentorPayoutAccountDO account) {
        String stored = account.getBankAccountNumberEncrypted();
        if (stored == null || stored.isBlank()) {
            return null;
        }
        return PayoutAccountCryptoUtil.decrypt(stored, encryptionKey);
    }
}
