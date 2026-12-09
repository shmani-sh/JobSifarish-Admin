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
        verify(notifications).publish(eq(mentor), eq(mentor), eq(NotificationType.SYSTEM_ALERT), eq(2L),
                contains("on hold"));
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
        verify(notifications).publish(eq(mentor), eq(mentor), eq(NotificationType.SYSTEM_ALERT), eq(3L),
                contains("verified"));
    }
}
