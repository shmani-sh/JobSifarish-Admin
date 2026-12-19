package com.jobSifarish.payment;

import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.service.AdminEmailAlertService;
import com.jobSifarish.payment.service.PayoutAccountVerifier;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PayoutAccountVerifierFlowTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final long DAY = 24 * 3_600_000L;

    private final MentorPayoutAccountDAO dao = mock(MentorPayoutAccountDAO.class);
    private final AdminEmailAlertService email = mock(AdminEmailAlertService.class);
    private final NotificationEventPublisher notifications = mock(NotificationEventPublisher.class);
    private final PaymentAuditLogDAO auditLogDAO = mock(PaymentAuditLogDAO.class);
    private final PayoutAccountVerifier verifier = new PayoutAccountVerifier(dao);
    private final UserDO mentor = new UserDO();
    private final AdminActor admin = new AdminActor(1L, "admin@jobsifarish.com", "ADMIN");

    PayoutAccountVerifierFlowTest() {
        ReflectionTestUtils.setField(verifier, "emailAlertService", email);
        ReflectionTestUtils.setField(verifier, "notificationPublisher", notifications);
        ReflectionTestUtils.setField(verifier, "paymentAuditLogDAO", auditLogDAO);
        mentor.setUserId(42L);
        mentor.setFullName("Asha Verma");
        mentor.setEmailAddress("asha@example.com");
    }

    private MentorPayoutAccountDO account(long id, String status, boolean primary, String masked) {
        return MentorPayoutAccountDO.builder()
                .id(id)
                .user(mentor)
                .accountHolderName("Asha Verma")
                .payoutMode("BANK_ACCOUNT")
                .maskedAccountNumber(masked)
                .verificationStatus(status)
                .isPrimary(primary)
                .verificationNote("FAILED".equals(status) ? "Name mismatch" : null)
                .build();
    }

    @Test
    void failedCheck_withNoOtherVerifiedAccount_emailsThatPayoutsAreOnHold() {
        MentorPayoutAccountDO failed = account(2L, "FAILED", false, "XXXX1111");
        when(dao.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor)).thenReturn(Optional.empty());

        verifier.alertVerificationFailed(mentor, failed);

        verify(email).sendPayoutAccountVerificationFailedEmail(eq("asha@example.com"), eq("Asha Verma"),
                eq("XXXX1111"), eq("Name mismatch"), isNull());
        verify(notifications).publish(systemAlert(2L, "on hold", true));
    }

    @Test
    void failedCheck_withVerifiedMainAccount_emailsThatPayoutsContinueThere() {
        MentorPayoutAccountDO failed = account(2L, "FAILED", false, "XXXX1111");
        when(dao.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor))
                .thenReturn(Optional.of(account(1L, "VERIFIED", true, "XXXX9999")));

        verifier.alertVerificationFailed(mentor, failed);

        verify(email).sendPayoutAccountVerificationFailedEmail(any(), any(), eq("XXXX1111"), any(), eq("XXXX9999"));
    }

    @Test
    void manualApproval_ofFailedReplacement_becomesMainAccount_withCoolOffAndAlert() {
        MentorPayoutAccountDO old = account(1L, "VERIFIED", true, "XXXX9999");
        MentorPayoutAccountDO failed = account(2L, "FAILED", false, "XXXX1111");
        when(dao.findById(2L)).thenReturn(Optional.of(failed));
        when(dao.existsByUserAndVerificationStatusAndIdNot(mentor, "VERIFIED", 2L)).thenReturn(true);
        when(dao.findByUserOrderByUpdatedAtDesc(mentor)).thenReturn(List.of(failed, old));

        verifier.verifyManually(2L, admin, "Documents checked", NOW);

        assertEquals("VERIFIED", failed.getVerificationStatus());
        assertTrue(failed.isPrimary());
        assertFalse(old.isPrimary());
        assertEquals(NOW + DAY, failed.getPayoutsAllowedAfter());
        verify(email).sendPayoutAccountChangedEmail(eq("asha@example.com"), any(), eq("XXXX1111"), eq(24L));
        verify(auditLogDAO).save(argThat(a -> "PAYOUT_ACCOUNT_VERIFIED_MANUALLY".equals(a.getEventType())));
    }

    @Test
    void manualApproval_ofFirstAccount_paysFromNow_andTellsTheMentor() {
        MentorPayoutAccountDO pending = account(3L, "PENDING", true, "XXXX3333");
        when(dao.findById(3L)).thenReturn(Optional.of(pending));
        when(dao.existsByUserAndVerificationStatusAndIdNot(mentor, "VERIFIED", 3L)).thenReturn(false);
        when(dao.findByUserOrderByUpdatedAtDesc(mentor)).thenReturn(List.of(pending));

        verifier.verifyManually(3L, admin, null, NOW);

        assertEquals("VERIFIED", pending.getVerificationStatus());
        assertTrue(pending.isPrimary());
        assertEquals(NOW, pending.getPayoutsAllowedAfter());
        verify(email, never()).sendPayoutAccountChangedEmail(any(), any(), any(), anyLong());
        verify(notifications).publish(systemAlert(3L, "verified", false));
    }

    @Test
    void manualApproval_ofAChangedAccountInsideIts24HourWait_paysFromNow_withoutASecondAlert() {
        // The user backend already e-mailed the mentor and set the 24-hour wait when the account was added.
        MentorPayoutAccountDO old = account(1L, "VERIFIED", false, "XXXX9999");
        MentorPayoutAccountDO waiting = account(5L, "PENDING", true, "XXXX5555");
        waiting.setPayoutsAllowedAfter(NOW + 20 * 3_600_000L);
        when(dao.findById(5L)).thenReturn(Optional.of(waiting));
        when(dao.existsByUserAndVerificationStatusAndIdNot(mentor, "VERIFIED", 5L)).thenReturn(true);
        when(dao.findByUserOrderByUpdatedAtDesc(mentor)).thenReturn(List.of(waiting, old));

        verifier.verifyManually(5L, admin, "Mentor confirmed by phone", NOW);

        assertEquals("VERIFIED", waiting.getVerificationStatus());
        assertTrue(waiting.isPrimary());
        assertEquals(NOW, waiting.getPayoutsAllowedAfter(), "the admin ends the wait early");
        verify(email, never()).sendPayoutAccountChangedEmail(any(), any(), any(), anyLong());
        verify(notifications).publish(systemAlert(5L, "verified", false));
    }

    @Test
    void manualRejection_ofPendingAccount_marksFailedClearsPrimaryAuditsAndAlerts() {
        MentorPayoutAccountDO pending = account(4L, "PENDING", true, "XXXX4444");
        var adminAudit = mock(com.jobSifarish.audit.AdminAuditService.class);
        ReflectionTestUtils.setField(verifier, "adminAuditService", adminAudit);
        when(dao.findById(4L)).thenReturn(Optional.of(pending));
        when(dao.save(any(MentorPayoutAccountDO.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dao.findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(mentor)).thenReturn(Optional.empty());

        MentorPayoutAccountDO result = verifier.rejectManually(4L, admin, "  Name mismatch with PAN  ", NOW);

        assertEquals("FAILED", result.getVerificationStatus());
        assertEquals("Name mismatch with PAN", result.getVerificationNote());
        assertFalse(result.isPrimary());
        assertEquals(NOW, result.getUpdatedAt());
        verify(auditLogDAO).save(argThat(a ->
                "PAYOUT_ACCOUNT_REJECTED_MANUALLY".equals(a.getEventType())
                        && "FAILED".equals(a.getNewStatus())));
        verify(adminAudit).record(
                eq("PAYOUT_ACCOUNT_REJECTED_MANUALLY"),
                eq(com.jobSifarish.audit.AuditTarget.PAYMENT),
                eq(4L),
                any(),
                any(),
                eq("Name mismatch with PAN"));
        verify(email).sendPayoutAccountVerificationFailedEmail(
                eq("asha@example.com"), eq("Asha Verma"), eq("XXXX4444"),
                eq("Name mismatch with PAN"), isNull());
        verify(notifications).publish(systemAlert(4L, "Name mismatch with PAN", true));
    }

    @Test
    void manualRejection_missingAccount_throwsNotFound() {
        when(dao.findById(999L)).thenReturn(Optional.empty());

        var ex = assertThrows(com.jobSifarish.exception.BusinessException.class,
                () -> verifier.rejectManually(999L, admin, "Invalid IFSC", NOW));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void manualRejection_alreadyVerifiedOrFailed_throwsConflict() {
        MentorPayoutAccountDO verified = account(5L, "VERIFIED", true, "XXXX5555");
        when(dao.findById(5L)).thenReturn(Optional.of(verified));
        var verifiedEx = assertThrows(com.jobSifarish.exception.BusinessException.class,
                () -> verifier.rejectManually(5L, admin, "Invalid IFSC", NOW));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, verifiedEx.getStatus());

        MentorPayoutAccountDO failed = account(6L, "FAILED", false, "XXXX6666");
        when(dao.findById(6L)).thenReturn(Optional.of(failed));
        var failedEx = assertThrows(com.jobSifarish.exception.BusinessException.class,
                () -> verifier.rejectManually(6L, admin, "Invalid IFSC", NOW));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, failedEx.getStatus());
    }

    @Test
    void manualRejection_blankOrTooLongReason_throwsBadRequest() {
        var blankEx = assertThrows(com.jobSifarish.exception.BusinessException.class,
                () -> verifier.rejectManually(1L, admin, "   ", NOW));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, blankEx.getStatus());

        String over300 = "x".repeat(301);
        var lenEx = assertThrows(com.jobSifarish.exception.BusinessException.class,
                () -> verifier.rejectManually(1L, admin, over300, NOW));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, lenEx.getStatus());
    }

    /** In-app alert from JobSifarish (no sender) to the mentor; skipEmail = the caller sends its own e-mail. */
    private com.jobSifarish.notification.event.NotificationEvent systemAlert(long accountId, String text, boolean skipEmail) {
        return org.mockito.ArgumentMatchers.argThat(e -> e != null && e.getSender() == null && e.getReceiver() == mentor
                && e.getType() == NotificationType.SYSTEM_ALERT && Long.valueOf(accountId).equals(e.getTypeId())
                && e.getMessage() != null && e.getMessage().contains(text) && e.isSkipEmail() == skipEmail);
    }
}
