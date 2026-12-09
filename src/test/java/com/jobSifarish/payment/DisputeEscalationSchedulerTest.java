package com.jobSifarish.payment;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.scheduler.DisputeEscalationScheduler;
import com.jobSifarish.payment.service.AdminEmailAlertService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DisputeEscalationSchedulerTest {

    private static final long NOW = 1_800_000_000_000L;

    private final PaymentDAO paymentDAO = mock(PaymentDAO.class);
    private final PaymentAuditLogDAO auditLogDAO = mock(PaymentAuditLogDAO.class);
    private final AdminUserDAO adminUserDAO = mock(AdminUserDAO.class);
    private final AdminEmailAlertService emailAlertService = mock(AdminEmailAlertService.class);
    private final DisputeEscalationScheduler scheduler = new DisputeEscalationScheduler(paymentDAO);

    DisputeEscalationSchedulerTest() {
        ReflectionTestUtils.setField(scheduler, "paymentAuditLogDAO", auditLogDAO);
        ReflectionTestUtils.setField(scheduler, "adminUserDAO", adminUserDAO);
        ReflectionTestUtils.setField(scheduler, "emailAlertService", emailAlertService);
        ReflectionTestUtils.setField(scheduler, "disputeEscalateAfterDays", 5L);
    }

    @Test
    void escalatesStaleDisputesOnce_andSkipsFreshOrLegacyUnstamped() {
        PaymentDO stale = new PaymentDO();
        stale.setPaymentId(60L);
        stale.setOrderId("order_60");
        stale.setDisputeStatus("RAISED");
        stale.setDisputeRaisedAt(NOW - 6 * 86_400_000L);
        stale.setNetPayoutAmount(900.0);

        PaymentDO fresh = new PaymentDO();
        fresh.setPaymentId(61L);
        fresh.setDisputeStatus("RAISED");
        fresh.setDisputeRaisedAt(NOW - 86_400_000L);

        PaymentDO unstamped = new PaymentDO();
        unstamped.setPaymentId(62L);
        unstamped.setDisputeStatus("RAISED");
        unstamped.setDisputeRaisedAt(null);

        AdminUserModel admin = AdminUserModel.builder()
                .adminId(9L)
                .emailAddress("admin@jobsifarish.com")
                .fullName("Platform Admin")
                .role(AdminRole.ADMIN)
                .isActive(true)
                .build();

        when(paymentDAO.findByDisputeStatus("RAISED")).thenReturn(List.of(stale, fresh, unstamped));
        when(adminUserDAO.findByRoleAndIsActiveTrueAndIsUserBlockedFalseAndIsDeletedFalse(AdminRole.ADMIN))
                .thenReturn(List.of(admin));

        scheduler.escalateStaleDisputes(NOW);
        scheduler.escalateStaleDisputes(NOW + 60_000L);

        assertNotNull(stale.getDisputeEscalatedAt());
        assertNull(fresh.getDisputeEscalatedAt());
        assertEquals(NOW, unstamped.getDisputeRaisedAt());
        assertNull(unstamped.getDisputeEscalatedAt());

        verify(emailAlertService, times(1)).sendDisputeEscalationAlertEmail(
                eq("admin@jobsifarish.com"), eq("Platform Admin"), eq(60L), anyLong());
        verify(auditLogDAO, times(1)).save(argThat(a -> "DISPUTE_ESCALATED".equals(a.getEventType())));
    }
}
