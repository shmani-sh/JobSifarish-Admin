package com.jobSifarish.payment.otp;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PayoutAccountOtpDAO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.entity.PayoutAccountOtpDO;
import com.jobSifarish.payment.service.AdminEmailAlertService;
import com.jobSifarish.payment.service.PayoutAccountVerifier;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Staff confirm a mentor's new payout account by phone: they send a one-time code to the mentor's e-mail (with a
 * comment for the audit log), the mentor reads it out, staff enter it, and the account becomes active at once.
 *
 * <p>Rules (configurable): a code is valid for 10 minutes and allows 3 wrong tries; at most 3 codes per mentor in
 * a 30-minute window, and at least 60 seconds between two codes. A new code cancels the previous one. Only a
 * hash of the code is stored; staff never see it. Works on the mentor's current account while it is PENDING.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayoutAccountOtpService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Kolkata"));

    private final PayoutAccountOtpDAO otpDAO;
    private final MentorPayoutAccountDAO accountDAO;
    private final UserDAO userDAO;
    private final PasswordEncoder passwordEncoder;
    private final AdminEmailAlertService emailService;
    private final PayoutAccountVerifier verifier;
    private final AdminAuditService adminAuditService;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.payout.otp.valid-minutes:10}")
    private long validMinutes = 10;

    @Value("${app.payout.otp.max-attempts:3}")
    private int maxAttempts = 3;

    @Value("${app.payout.otp.max-sends:3}")
    private int maxSends = 3;

    @Value("${app.payout.otp.cooldown-minutes:30}")
    private long cooldownMinutes = 30;

    @Value("${app.payout.otp.resend-seconds:60}")
    private long resendSeconds = 60;

    // ---------------------------------------------------------------- status

    @Transactional(readOnly = true)
    public PayoutAccountOtpStatusDTO status(String mentorIdentifier, long now) {
        UserDO mentor = mentor(mentorIdentifier);
        MentorPayoutAccountDO account = accountDAO.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor).orElse(null);
        return status(mentor, account, now);
    }

    private PayoutAccountOtpStatusDTO status(UserDO mentor, MentorPayoutAccountDO account, long now) {
        PayoutAccountOtpDO latest = otpDAO.findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(mentor.getUserId()).orElse(null);
        List<PayoutAccountOtpDO> recent = recent(mentor, now);
        String codeStatus = "NONE";
        Integer triesLeft = null;
        if (latest != null) {
            codeStatus = PayoutAccountOtpDO.ACTIVE.equals(latest.getStatus()) && now > latest.getExpiresAt()
                    ? PayoutAccountOtpDO.EXPIRED : latest.getStatus();
            if (PayoutAccountOtpDO.ACTIVE.equals(codeStatus)) {
                triesLeft = Math.max(0, maxAttempts - latest.getAttempts());
            }
        }
        Long next = nextSendAllowedAt(recent, now);
        return new PayoutAccountOtpStatusDTO(
                HashIdUtil.encode(mentor.getUserId()), mentor.getFullName(), mentor.getMobileNumber(),
                maskEmail(mentor.getEmailAddress()),
                account != null ? account.getId() : null,
                account != null ? PayoutAccountVerifier.maskedDestination(account) : null,
                account != null ? account.getVerificationStatus() : null,
                codeStatus,
                latest != null ? latest.getCreatedAt() : null,
                latest != null ? latest.getExpiresAt() : null,
                triesLeft,
                latest != null ? latest.getSentByEmail() : null,
                latest != null ? latest.getComment() : null,
                recent.size(), maxSends, cooldownMinutes,
                next != null && next > now ? next : null);
    }

    // ---------------------------------------------------------------- send

    @Transactional
    public PayoutAccountOtpStatusDTO send(String mentorIdentifier, String comment, AdminActor admin, long now) {
        UserDO mentor = mentor(mentorIdentifier);
        MentorPayoutAccountDO account = pendingAccount(mentor);
        if (mentor.getEmailAddress() == null || mentor.getEmailAddress().isBlank()) {
            throw BusinessException.conflict("This mentor has no e-mail address, so a code cannot be sent");
        }
        if (!emailService.canSend()) {
            throw BusinessException.unavailable("E-mail is not set up on this server, so a code cannot be sent");
        }

        List<PayoutAccountOtpDO> recent = recent(mentor, now);
        if (recent.size() >= maxSends) {
            long next = recent.get(recent.size() - maxSends).getCreatedAt() + cooldownMinutes * 60_000L;
            throw tooMany(maxSends + " codes were already sent in the last " + cooldownMinutes
                    + " minutes. The next code can be sent at " + WHEN.format(Instant.ofEpochMilli(next)) + " IST.");
        }
        if (!recent.isEmpty()) {
            long wait = recent.get(recent.size() - 1).getCreatedAt() + resendSeconds * 1000L - now;
            if (wait > 0) {
                throw tooMany("Please wait " + ((wait + 999) / 1000) + " seconds before sending another code.");
            }
        }

        for (PayoutAccountOtpDO old : otpDAO.findByMentorUserIdAndStatus(mentor.getUserId(), PayoutAccountOtpDO.ACTIVE)) {
            old.setStatus(PayoutAccountOtpDO.REPLACED);
            old.setClosedAt(now);
            otpDAO.save(old);
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        String cleanComment = comment == null ? null : comment.trim();
        PayoutAccountOtpDO otp = otpDAO.save(PayoutAccountOtpDO.builder()
                .accountId(account.getId())
                .mentorUserId(mentor.getUserId())
                .codeHash(passwordEncoder.encode(code))
                .status(PayoutAccountOtpDO.ACTIVE)
                .attempts(0)
                .comment(cleanComment)
                .sentByAdminId(admin != null ? admin.adminId() : null)
                .sentByEmail(admin != null ? admin.email() : null)
                .createdAt(now)
                .expiresAt(now + validMinutes * 60_000L)
                .build());

        try {
            emailService.sendPayoutAccountOtpEmail(mentor.getEmailAddress(), mentor.getFullName(),
                    PayoutAccountVerifier.maskedDestination(account), code, validMinutes);
        } catch (Exception e) {
            log.warn("Payout account code e-mail to mentor {} failed: {}", mentor.getUserId(), e.getMessage());
            // the whole send is rolled back: it does not count towards the limit
            throw BusinessException.unavailable("The code could not be e-mailed to the mentor. Please try again.");
        }

        adminAuditService.record("PAYOUT_ACCOUNT_OTP_SENT", AuditTarget.PAYMENT, account.getId(), null,
                AdminAuditService.snapshot("mentorUserId", HashIdUtil.encode(mentor.getUserId()),
                        "sentTo", maskEmail(mentor.getEmailAddress()), "otpId", otp.getId(), "expiresAt", otp.getExpiresAt()),
                cleanComment);
        return status(mentor, account, now);
    }

    // ---------------------------------------------------------------- verify

    /**
     * Checks the code the mentor read out. Right: the account becomes active at once. Wrong: one try is used
     * (the count is kept even though the request fails); after the last try the code is blocked.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public MentorPayoutAccountDO verify(String mentorIdentifier, String code, AdminActor admin, long now) {
        UserDO mentor = mentor(mentorIdentifier);
        PayoutAccountOtpDO otp = otpDAO.findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(mentor.getUserId())
                .filter(o -> PayoutAccountOtpDO.ACTIVE.equals(o.getStatus()))
                .orElseThrow(() -> BusinessException.badRequest("There is no active code for this mentor. Send a new code."));

        if (now > otp.getExpiresAt()) {
            close(otp, PayoutAccountOtpDO.EXPIRED, now);
            throw BusinessException.badRequest("This code has expired. Send a new code.");
        }
        MentorPayoutAccountDO account = accountDAO.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor).orElse(null);
        if (account == null || !account.getId().equals(otp.getAccountId())
                || !"PENDING".equalsIgnoreCase(account.getVerificationStatus())) {
            close(otp, PayoutAccountOtpDO.REPLACED, now);
            throw BusinessException.conflict("The mentor's payout account has changed or is no longer waiting for "
                    + "confirmation since this code was sent. Check the account and send a new code if needed.");
        }

        String entered = code == null ? "" : code.trim();
        if (!entered.matches("\\d{6}") || !passwordEncoder.matches(entered, otp.getCodeHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            int left = maxAttempts - otp.getAttempts();
            if (left <= 0) {
                close(otp, PayoutAccountOtpDO.LOCKED, now);
                adminAuditService.record("PAYOUT_ACCOUNT_OTP_LOCKED", AuditTarget.PAYMENT, account.getId(), null,
                        AdminAuditService.snapshot("mentorUserId", HashIdUtil.encode(mentor.getUserId()), "otpId", otp.getId()),
                        "Too many wrong codes");
                throw BusinessException.badRequest("Wrong code. Too many wrong tries: this code is now blocked. Send a new code.");
            }
            otpDAO.save(otp);
            throw BusinessException.badRequest("Wrong code. " + left + (left == 1 ? " try" : " tries") + " left.");
        }

        otp.setVerifiedByEmail(admin != null ? admin.email() : null);
        close(otp, PayoutAccountOtpDO.VERIFIED, now);
        String note = "Confirmed by the mentor with a one-time code by phone." + (otp.getComment() != null ? " " + otp.getComment() : "");
        String before = account.getVerificationStatus();
        MentorPayoutAccountDO updated = verifier.verifyManually(account.getId(), admin, note, now);
        adminAuditService.record("PAYOUT_ACCOUNT_VERIFIED_BY_OTP", AuditTarget.PAYMENT, account.getId(),
                AdminAuditService.snapshot("verificationStatus", before),
                AdminAuditService.snapshot("verificationStatus", updated.getVerificationStatus(), "isPrimary", updated.isPrimary(),
                        "otpId", otp.getId(), "codeSentBy", otp.getSentByEmail()),
                note);
        return updated;
    }

    // ---------------------------------------------------------------- helpers

    private void close(PayoutAccountOtpDO otp, String status, long now) {
        otp.setStatus(status);
        otp.setClosedAt(now);
        otpDAO.save(otp);
    }

    private List<PayoutAccountOtpDO> recent(UserDO mentor, long now) {
        return otpDAO.findByMentorUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(
                mentor.getUserId(), now - cooldownMinutes * 60_000L);
    }

    private Long nextSendAllowedAt(List<PayoutAccountOtpDO> recent, long now) {
        if (recent.isEmpty()) return null;
        long next = recent.get(recent.size() - 1).getCreatedAt() + resendSeconds * 1000L;
        if (recent.size() >= maxSends) {
            next = Math.max(next, recent.get(recent.size() - maxSends).getCreatedAt() + cooldownMinutes * 60_000L);
        }
        return next;
    }

    private MentorPayoutAccountDO pendingAccount(UserDO mentor) {
        MentorPayoutAccountDO account = accountDAO.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor)
                .orElseThrow(() -> BusinessException.conflict("This mentor has no payout account"));
        if (!"PENDING".equalsIgnoreCase(account.getVerificationStatus())) {
            throw BusinessException.conflict("The mentor's payout account is " + account.getVerificationStatus()
                    + ", not waiting for confirmation");
        }
        return account;
    }

    /** Mentor by the user id the admin API returns, a plain number, or e-mail. */
    private UserDO mentor(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw BusinessException.badRequest("Mentor user id is required");
        }
        String clean = identifier.trim();
        UserDO user = null;
        if (clean.contains("@")) {
            user = userDAO.findByEmailAddress(clean);
        } else {
            Long id = HashIdUtil.decodeOrParse(clean);
            if (id != null) user = userDAO.findById(id).orElse(null);
        }
        if (user == null) throw BusinessException.notFound("Mentor not found: " + identifier);
        return user;
    }

    static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return null;
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String shown = name.length() <= 2 ? name.substring(0, 1) : name.substring(0, 2);
        return shown + "***" + email.substring(at);
    }

    private static BusinessException tooMany(String message) {
        return new BusinessException(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
