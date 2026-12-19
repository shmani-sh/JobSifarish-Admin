package com.jobSifarish.payment.service;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.user.entity.UserDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Objects;

/**
 * Manual admin verification and mentor security alerts for mentor payout accounts.
 */
@Slf4j
@Service
public class PayoutAccountVerifier {

    static final String NAME_MISMATCH_NOTE = "The name on this account doesn't match the name on your JobSifarish "
            + "profile. Use an account in your own name, or contact support if your profile name is different.";

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")
            .withZone(ZoneId.of("Asia/Kolkata"));

    private final MentorPayoutAccountDAO accountDAO;

    @Autowired(required = false)
    private PaymentAuditLogDAO paymentAuditLogDAO;

    @Autowired(required = false)
    private AdminAuditService adminAuditService;

    @Autowired(required = false)
    private NotificationEventPublisher notificationPublisher;

    @Autowired(required = false)
    private AdminEmailAlertService emailAlertService;

    @Value("${app.payout.account-change-cooloff-hours:24}")
    private long coolOffHours = 24;

    public PayoutAccountVerifier(MentorPayoutAccountDAO accountDAO) {
        this.accountDAO = accountDAO;
    }

    /**
     * Marks a payout account VERIFIED manually after support checks the mentor's documents, sets it as the
     * primary payout account, and applies the replacement cool-off + security alert if it replaces another
     * verified account.
     */
    @Transactional
    public MentorPayoutAccountDO verifyManually(Long accountId, AdminActor admin, String notes, long now) {
        MentorPayoutAccountDO account = accountDAO.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Payout account not found"));
        if ("VERIFIED".equalsIgnoreCase(account.getVerificationStatus()) && account.isPrimary()) {
            return account;
        }
        UserDO mentor = account.getUser();
        // Since 18 Dec 2026 the user backend announces every new account to the mentor (e-mail + in-app) and
        // keeps it PENDING for 24 h with the end time in payoutsAllowedAfter. Confirming such an account here
        // ends that wait early: no second cool-off and no second alert.
        boolean alreadyAnnounced = "PENDING".equalsIgnoreCase(account.getVerificationStatus())
                && account.getPayoutsAllowedAfter() != null;
        boolean replacing = isReplacement(mentor, account) && !alreadyAnnounced;
        if (!"VERIFIED".equalsIgnoreCase(account.getVerificationStatus()) || replacing) {
            markVerified(account, mentor, now, replacing);
        }
        for (MentorPayoutAccountDO other : accountDAO.findByUserOrderByUpdatedAtDesc(mentor)) {
            if (other.isPrimary() && !Objects.equals(other.getId(), account.getId())) {
                other.setPrimary(false);
                other.setUpdatedAt(now);
                accountDAO.save(other);
            }
        }
        account.setPrimary(true);
        account.setUpdatedAt(now);
        accountDAO.save(account);
        audit(mentor, account, "PAYOUT_ACCOUNT_VERIFIED_MANUALLY", "VERIFIED",
                admin != null ? admin.actorRoleOrDefault() : "ADMIN",
                admin != null ? admin.adminId() : null, notes, now);
        if (replacing) {
            alertAccountChange(mentor, account);
        } else {
            notifyMentor(mentor, account, "Your payout account " + maskedDestination(account)
                    + " has been verified by our support team.", true);
        }
        return account;
    }

    /**
     * Marks a PENDING payout account FAILED manually with a reason, clears its primary flag,
     * writes both payment and admin audit records, and alerts the mentor via notification + email.
     */
    @Transactional
    public MentorPayoutAccountDO rejectManually(Long accountId, AdminActor admin, String reason, long now) {
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("Rejection reason is required");
        }
        String cleanReason = reason.trim();
        if (cleanReason.length() > 300) {
            throw BusinessException.badRequest("Rejection reason cannot exceed 300 characters");
        }
        MentorPayoutAccountDO account = accountDAO.findById(accountId)
                .orElseThrow(() -> BusinessException.notFound("Payout account not found"));
        if ("VERIFIED".equalsIgnoreCase(account.getVerificationStatus())) {
            throw BusinessException.conflict("Verified payout account cannot be rejected");
        }
        if ("FAILED".equalsIgnoreCase(account.getVerificationStatus())) {
            throw BusinessException.conflict("Payout account is already rejected");
        }
        Map<String, Object> beforeSnapshot = AdminAuditService.snapshot(
                "verificationStatus", account.getVerificationStatus(),
                "isPrimary", account.isPrimary(),
                "verificationNote", account.getVerificationNote());

        account.setVerificationStatus("FAILED");
        account.setVerificationNote(cleanReason);
        account.setPrimary(false);
        account.setUpdatedAt(now);
        MentorPayoutAccountDO updated = accountDAO.save(account);

        UserDO mentor = updated.getUser();
        audit(mentor, updated, "PAYOUT_ACCOUNT_REJECTED_MANUALLY", "FAILED",
                admin != null ? admin.actorRoleOrDefault() : "ADMIN",
                admin != null ? admin.adminId() : null, cleanReason, now);
        if (adminAuditService != null) {
            adminAuditService.record(
                    "PAYOUT_ACCOUNT_REJECTED_MANUALLY",
                    AuditTarget.PAYMENT,
                    accountId,
                    beforeSnapshot,
                    AdminAuditService.snapshot(
                            "verificationStatus", updated.getVerificationStatus(),
                            "isPrimary", updated.isPrimary(),
                            "verificationNote", updated.getVerificationNote()),
                    cleanReason);
        }
        alertVerificationFailed(mentor, updated);
        return updated;
    }

    public boolean isReplacement(UserDO mentor, MentorPayoutAccountDO account) {
        if (mentor == null) {
            return false;
        }
        return accountDAO.existsByUserAndVerificationStatusAndIdNot(
                mentor, "VERIFIED", account.getId() != null ? account.getId() : -1L);
    }

    public void alertVerificationFailed(UserDO mentor, MentorPayoutAccountDO failed) {
        if (mentor == null) {
            return;
        }
        String destination = maskedDestination(failed);
        String stillPaidTo = accountDAO.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor)
                .filter(a -> !Objects.equals(a.getId(), failed.getId()))
                .filter(a -> "VERIFIED".equalsIgnoreCase(a.getVerificationStatus()))
                .map(PayoutAccountVerifier::maskedDestination)
                .orElse(null);
        notifyMentor(mentor, failed, "We couldn't verify your payout account " + destination + ": "
                + failed.getVerificationNote() + " Please update your payout details."
                + (stillPaidTo == null ? " Your payouts are on hold until then." : ""), false);
        if (emailAlertService != null && mentor.getEmailAddress() != null && !mentor.getEmailAddress().isBlank()) {
            try {
                emailAlertService.sendPayoutAccountVerificationFailedEmail(
                        mentor.getEmailAddress(), mentor.getFullName(), destination,
                        failed.getVerificationNote(), stillPaidTo);
            } catch (Exception e) {
                log.warn("Payout verification failure e-mail failed for mentor {}: {}", mentor.getUserId(), e.getMessage());
            }
        }
    }

    public void alertAccountChange(UserDO mentor, MentorPayoutAccountDO account) {
        if (mentor == null) {
            return;
        }
        String destination = maskedDestination(account);
        notifyMentor(mentor, account, "Your payout account was changed to " + destination
                + ". Payouts to it start " + coolOffHours + " hours after it is verified. If you didn't do this, "
                + "change your password and contact support now.", false);
        if (emailAlertService != null && mentor.getEmailAddress() != null && !mentor.getEmailAddress().isBlank()) {
            try {
                emailAlertService.sendPayoutAccountChangedEmail(
                        mentor.getEmailAddress(), mentor.getFullName(), destination, coolOffHours);
            } catch (Exception e) {
                log.warn("Payout account change e-mail failed for mentor {}: {}", mentor.getUserId(), e.getMessage());
            }
        }
    }

    private void markVerified(MentorPayoutAccountDO account, UserDO mentor, long now, boolean replacing) {
        account.setVerificationStatus("VERIFIED");
        account.setVerifiedAt(now);
        long allowedAfter = replacing ? now + coolOffHours * 3_600_000L : now;
        account.setPayoutsAllowedAfter(allowedAfter);
        account.setVerificationNote(replacing
                ? "Verified. Payouts to this new account start from " + WHEN.format(Instant.ofEpochMilli(allowedAfter)) + " IST."
                : null);
        audit(mentor, account, "PAYOUT_ACCOUNT_VERIFIED", "VERIFIED", "SYSTEM", null,
                replacing ? "Replacement account; payouts allowed after " + allowedAfter : "First payout account", now);
    }

    public static String maskedDestination(MentorPayoutAccountDO account) {
        return "UPI".equalsIgnoreCase(account.getPayoutMode())
                ? PayoutAccountCryptoUtil.maskUpi(account.effectiveUpiId())
                : account.getMaskedAccountNumber();
    }

    /**
     * In-app alert from JobSifarish (no sender). {@code alsoEmail}: also the general notification e-mail; false when the
     * caller sends its own dedicated e-mail, so the mentor never gets the same news twice.
     */
    private void notifyMentor(UserDO mentor, MentorPayoutAccountDO account, String message, boolean alsoEmail) {
        if (notificationPublisher == null || mentor == null) {
            return;
        }
        try {
            notificationPublisher.publish(com.jobSifarish.notification.event.NotificationEvent.builder()
                    .receiver((UserDO) org.hibernate.Hibernate.unproxy(mentor))
                    .type(NotificationType.SYSTEM_ALERT)
                    .typeId(account.getId())
                    .title(NotificationType.SYSTEM_ALERT.getDefaultTitle())
                    .message(message)
                    .skipEmail(!alsoEmail)
                    .build());
        } catch (Exception e) {
            log.warn("Payout account notification failed: {}", e.getMessage());
        }
    }

    private void audit(UserDO mentor, MentorPayoutAccountDO account, String event, String newStatus,
                       String actorRole, Long actorId, String details, long now) {
        if (paymentAuditLogDAO == null) {
            return;
        }
        try {
            paymentAuditLogDAO.save(PaymentAuditLogDO.builder()
                    .actorUserId(actorId != null ? actorId : (mentor != null ? mentor.getUserId() : null))
                    .actorRole(actorRole)
                    .eventType(event)
                    .newStatus(newStatus)
                    .details("payoutAccountId=" + account.getId() + (details != null ? "; " + details : ""))
                    .createdAt(now)
                    .build());
        } catch (Exception e) {
            log.warn("Payout account audit log failed: {}", e.getMessage());
        }
    }
}
