package com.jobSifarish.payment;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dao.PlatformSettingDAO;
import com.jobSifarish.payment.dao.MentorWalletLedgerDAO;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.entity.MentorWalletLedgerDO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PlatformSettingDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway;
import com.jobSifarish.payment.gateway.PaymentGateway;
import com.jobSifarish.payment.gateway.PaytmAdminGateway;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.payment.service.impl.PaymentAdminServiceImpl;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentAdminServiceTest {

    private static final long DAY = 24L * 60 * 60 * 1000;

    @Mock PaymentDAO paymentDAO;
    @Mock PlatformSettingDAO platformSettingDAO;
    @Mock LiveSessionDAO liveSessionDAO;
    @Mock UserDAO userDAO;
    @Mock PaymentGateway gateway;
    @Mock AdminAuditService audit;
    @Mock CurrentAdmin currentAdmin;
    @Mock NotificationEventPublisher notifications;
    @Mock PaytmAdminGateway paytmGateway;
    @Mock PaymentAuditLogDAO paymentAuditLogDAO;
    @Mock MentorWalletLedgerDAO mentorWalletLedgerDAO;
    @Mock ReportUserDAO reportUserDAO;

    @InjectMocks PaymentAdminServiceImpl service;

    private PaymentDO payment;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "paytmGateway", paytmGateway);
        ReflectionTestUtils.setField(service, "paymentAuditLogDAO", paymentAuditLogDAO);
        ReflectionTestUtils.setField(service, "mentorWalletLedgerDAO", mentorWalletLedgerDAO);
        ReflectionTestUtils.setField(service, "reportUserDAO", reportUserDAO);

        AdminUserModel admin = AdminUserModel.builder()
                .adminId(1L)
                .emailAddress("admin@example.com")
                .fullName("Admin")
                .password("encoded")
                .role(AdminRole.ADMIN)
                .isActive(true)
                .build();
        when(currentAdmin.get()).thenReturn(admin);

        payment = new PaymentDO();
        payment.setPaymentId(42L);
        payment.setPaymentAmount(1000.0);
        payment.setPaymentStatus("SUCCESS");
        payment.setTransactionId("pay_ABC123");
        payment.setPlatformCommissionPercentage(10.0);
        payment.setEscrowStatus(EscrowStatus.PAYOUT_HOLD);
        payment.setExpectedPayoutDate(System.currentTimeMillis() - DAY);
        when(paymentDAO.findByIdForUpdate(42L)).thenReturn(Optional.of(payment));
        when(paymentDAO.findById(42L)).thenReturn(Optional.of(payment));
        when(gateway.fetchPayment("pay_ABC123")).thenReturn(new GatewayPayment("pay_ABC123", "captured", 100000L, 0L, "order_1"));
    }

    private static PayoutDisbursementRequestDTO payout(String ref) {
        return PayoutDisbursementRequestDTO.builder().payoutReference(ref).payoutMethod("BANK_TRANSFER").build();
    }

    @Test
    void disbursesOnlyAfterGatewayVerificationAndRecordsTheRealReference() {
        var result = service.disbursePayout(42L, payout("UTR123456789"));

        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.DISBURSED);
        assertThat(payment.getPayoutTransactionId()).isEqualTo("UTR123456789");
        assertThat(payment.getPayoutApprovedBy()).isEqualTo("admin@example.com");
        assertThat(payment.getNetPayoutAmount()).isEqualTo(900.0);
        assertThat(result.getNetPayoutAmount()).isEqualTo(900.0);
        verify(gateway).fetchPayment("pay_ABC123");
        verify(audit).record(eq("PAYOUT_DISBURSED"), any(), eq(42L), any(), any(), any());
    }

    @Test
    void refusesSecondPayoutOfTheSamePayment() {
        payment.setEscrowStatus(EscrowStatus.DISBURSED);
        payment.setDisbursedAt(System.currentTimeMillis());

        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR999999999")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already disbursed");
        verify(audit, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void refusesPayoutBeforeTheHoldEnds() {
        payment.setExpectedPayoutDate(System.currentTimeMillis() + DAY);
        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR123456789")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("hold period");
    }

    @Test
    void refusesPayoutWhileDisputeIsOpen() {
        payment.setDispute(DisputeStatus.RAISED);
        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR123456789")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("dispute");
    }

    @Test
    void refusesPayoutWhenGatewayShowsARefundOrDifferentAmount() {
        when(gateway.fetchPayment("pay_ABC123")).thenReturn(new GatewayPayment("pay_ABC123", "captured", 90000L, 10000L, null));
        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR123456789")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already refunded")
                .hasMessageContaining("amount mismatch");
        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.PAYOUT_HOLD);
    }

    @Test
    void refusesReusedTransferReference() {
        when(paymentDAO.existsByPayoutTransactionId("UTR123456789")).thenReturn(true);
        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR123456789")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already recorded");
    }

    @Test
    void refundToLearnerGoesThroughRazorpayAndWaitsForConfirmation() {
        payment.setEscrowStatus(EscrowStatus.DISPUTED_ON_HOLD);
        payment.setDispute(DisputeStatus.RAISED);
        when(gateway.refund(eq("pay_ABC123"), eq(100000L), anyString(), anyMap()))
                .thenReturn(new GatewayRefund("rfnd_1", "pending", 100000L));

        service.resolveDispute(42L, new DisputeResolutionRequestDTO("REFUND_TO_LEARNER", "Mentor did not attend"));

        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.REFUND_PENDING);
        assertThat(payment.getRefundId()).isEqualTo("rfnd_1");
        assertThat(payment.getDispute()).isEqualTo(DisputeStatus.RESOLVED_REFUNDED);
        assertThat(payment.getPaymentStatus()).isEqualTo("SUCCESS"); // only REFUNDED once Razorpay confirms
    }

    @Test
    void processedRefundIsMarkedRefunded() {
        when(gateway.refund(anyString(), anyLong(), anyString(), anyMap()))
                .thenReturn(new GatewayRefund("rfnd_2", "processed", 100000L));

        service.refundPayment(42L, new RefundRequestDTO("Duplicate charge"));

        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(payment.getPaymentStatus()).isEqualTo("REFUNDED");
        assertThat(payment.getRefundedAt()).isNotNull();
    }

    @Test
    void cannotRefundMoneyAlreadyPaidToTheMentor() {
        payment.setEscrowStatus(EscrowStatus.DISBURSED);
        assertThatThrownBy(() -> service.refundPayment(42L, new RefundRequestDTO("Customer asked")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already released");
        verify(gateway, never()).refund(anyString(), anyLong(), anyString(), anyMap());
    }

    @Test
    void releaseToMentorDoesNotPayAutomatically() {
        payment.setEscrowStatus(EscrowStatus.DISPUTED_ON_HOLD);
        payment.setDispute(DisputeStatus.RAISED);

        service.resolveDispute(42L, new DisputeResolutionRequestDTO("RELEASE_TO_MENTOR", "Session evidence verified"));

        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.PAYOUT_HOLD);
        assertThat(payment.getDispute()).isEqualTo(DisputeStatus.RESOLVED);
        assertThat(payment.getDisbursedAt()).isNull();
    }

    @Test
    void cannotResolveADisputeThatIsNotOpen() {
        assertThatThrownBy(() -> service.resolveDispute(42L, new DisputeResolutionRequestDTO("REFUND_TO_LEARNER", "notes")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("no open dispute");
    }

    @Test
    void grossUpPaymentsCalculateCommissionOnSessionBaseAmountOnly() {
        payment.setSessionBaseAmount(1000.0);
        payment.setLearnerGatewayCharge(24.17);
        payment.setPaymentAmount(1024.17);
        when(gateway.fetchPayment("pay_ABC123")).thenReturn(new GatewayPayment("pay_ABC123", "captured", 102417L, 0L, "order_1"));

        var res = service.disbursePayout(42L, payout("UTR_OPT_A_001"));
        assertThat(payment.getPlatformCommissionAmount()).isEqualTo(100.0);
        assertThat(payment.getNetPayoutAmount()).isEqualTo(900.0);
        assertThat(res.getSessionBaseAmount()).isEqualTo(1000.0);
        assertThat(res.getLearnerGatewayCharge()).isEqualTo(24.17);
    }

    @Test
    void allowsPartialRefundCancelCompensationPayoutWhenGatewayBalanceCoversCompensation() {
        payment.setEscrowStatus(EscrowStatus.CANCEL_COMPENSATION_PROCESSING);
        payment.setSessionBaseAmount(1000.0);
        payment.setLearnerGatewayCharge(24.17);
        payment.setPaymentAmount(1024.17);
        payment.setRefundAmount(300.0);
        payment.setPlatformCommissionAmount(100.0);
        payment.setNetPayoutAmount(600.0);
        when(gateway.fetchPayment("pay_ABC123")).thenReturn(new GatewayPayment("pay_ABC123", "captured", 102417L, 30000L, "order_1"));

        var verification = service.verifyForPayout(42L);
        assertThat(verification.isEligibleForPayout()).isTrue();
        assertThat(verification.getBlockers()).isEmpty();

        var disbursed = service.disbursePayout(42L, payout("UTR_COMP_001"));
        assertThat(disbursed.getEscrowStatus()).isEqualTo("DISBURSED");
        assertThat(disbursed.getNetPayoutAmount()).isEqualTo(600.0);
    }

    @Test
    void blocksPayoutWhenMentorHasOpenSafetyReport() {
        UserDO mentor = new UserDO();
        mentor.setUserId(99L);
        payment.setPaymentReceivedUserDO(mentor);
        when(reportUserDAO.existsOpenReportAgainst(eq(mentor), any())).thenReturn(true);

        var verification = service.verifyForPayout(42L);
        assertThat(verification.isEligibleForPayout()).isFalse();
        assertThat(verification.getBlockers()).anyMatch(b -> b.contains("open abuse/safety report"));
    }

    @Test
    void routesPaytmPaymentsThroughPaytmAdminGateway() {
        payment.setPaymentGateway("PAYTM");
        payment.setOrderId("JS_PTM_12345");
        payment.setTransactionId("TXN_PTM_999");
        when(paytmGateway.fetchPayment(payment)).thenReturn(new GatewayPayment("TXN_PTM_999", "captured", 100000L, 0L, "JS_PTM_12345"));
        when(paytmGateway.refund(payment, 100000L, "adm-42")).thenReturn(new GatewayRefund("RFND_PTM_1", "processed", 100000L));

        var verify = service.verifyForPayout(42L);
        assertThat(verify.getPaymentGateway()).isEqualTo("Paytm");
        assertThat(verify.isEligibleForPayout()).isTrue();

        var refunded = service.refundPayment(42L, new RefundRequestDTO("Learner request"));
        assertThat(refunded.getRefundId()).isEqualTo("RFND_PTM_1");
        assertThat(refunded.getRefundStatus()).isEqualTo("PROCESSED");
        verify(gateway, never()).fetchPayment(anyString());
    }

    private CashfreeAdminGateway cashfreePayment() {
        CashfreeAdminGateway cashfree = mock(CashfreeAdminGateway.class);
        when(cashfree.isConfigured()).thenReturn(true);
        ReflectionTestUtils.setField(service, "cashfreeGateway", cashfree);
        payment.setPaymentGateway("CASHFREE");
        payment.setOrderId("JS1797481492abc");
        payment.setTransactionId("1486946027836537344");
        return cashfree;
    }

    @Test
    void routesCashfreePaymentsThroughCashfree_payoutCheckRefundAndReconcile() {
        CashfreeAdminGateway cashfree = cashfreePayment();
        when(cashfree.fetchPayment("JS1797481492abc", "1486946027836537344"))
                .thenReturn(new GatewayPayment("1486946027836537344", "captured", 100000L, 0L, "JS1797481492abc"));
        when(cashfree.refund(eq("JS1797481492abc"), eq(100000L), eq("adm-42"), contains("Learner request")))
                .thenReturn(new GatewayRefund("adm42", "pending", 100000L));
        when(cashfree.fetchRefund("JS1797481492abc", "adm42")).thenReturn(new GatewayRefund("adm42", "processed", 100000L));

        var verify = service.verifyForPayout(42L);
        assertThat(verify.getPaymentGateway()).isEqualTo("Cashfree");
        assertThat(verify.getGatewayPaymentId()).isEqualTo("1486946027836537344");
        assertThat(verify.isEligibleForPayout()).isTrue();

        var refunded = service.refundPayment(42L, new RefundRequestDTO("Learner request"));
        assertThat(refunded.getRefundId()).isEqualTo("adm42");
        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.REFUND_PENDING);

        service.reconcileRefund(42L);
        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(payment.getRefundStatus()).isEqualTo("PROCESSED");

        verify(gateway, never()).fetchPayment(anyString());
        verify(gateway, never()).refund(anyString(), anyLong(), anyString(), any());
        verify(paytmGateway, never()).fetchPayment(any());
    }

    @Test
    void cashfreePaymentWithoutItsPaymentIdIsCheckedByOrderId() {
        CashfreeAdminGateway cashfree = cashfreePayment();
        payment.setTransactionId(null);
        when(cashfree.fetchPayment("JS1797481492abc", "JS1797481492abc"))
                .thenReturn(new GatewayPayment("1486946027836537344", "captured", 100000L, 0L, "JS1797481492abc"));

        assertThat(service.verifyForPayout(42L).isEligibleForPayout()).isTrue();
    }

    @Test
    void cashfreePayoutIsBlockedWhileARefundIsOnItsWay() {
        CashfreeAdminGateway cashfree = cashfreePayment();
        when(cashfree.fetchPayment("JS1797481492abc", "1486946027836537344"))
                .thenReturn(new GatewayPayment("1486946027836537344", "captured", 100000L, 40000L, "JS1797481492abc"));

        var verify = service.verifyForPayout(42L);
        assertThat(verify.isEligibleForPayout()).isFalse();
        assertThat(verify.getBlockers()).anyMatch(b -> b.contains("Cashfree shows") && b.contains("already refunded"));
        assertThatThrownBy(() -> service.disbursePayout(42L, payout("UTR555555555")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already refunded");
        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.PAYOUT_HOLD);
    }

    @Test
    void cashfreePaymentIsNeverSentToRazorpayWhenCashfreeIsNotConfigured() {
        payment.setPaymentGateway("CASHFREE");
        payment.setOrderId("JS1797481492abc");
        payment.setTransactionId("1486946027836537344");

        assertThatThrownBy(() -> service.refundPayment(42L, new RefundRequestDTO("Learner request")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cashfree gateway is not configured");
        verify(gateway, never()).fetchPayment(anyString());
        verify(gateway, never()).refund(anyString(), anyLong(), anyString(), any());
    }

    @Test
    void requeuesFailedAutomatedPayoutBackToPayoutHold() {
        payment.setEscrowStatus(EscrowStatus.PAYOUT_FAILED);
        payment.setPayoutFailureReason("IMPS timeout");

        var res = service.requeueFailedPayout(42L, "Mentor updated IFSC");
        assertThat(payment.getEscrowStatus()).isEqualTo(EscrowStatus.PAYOUT_HOLD);
        assertThat(payment.getPayoutFailureReason()).isNull();
        assertThat(res.getEscrowStatus()).isEqualTo("PAYOUT_HOLD");
        verify(audit).record(eq("PAYOUT_REQUEUED"), any(), eq(42L), any(), any(), eq("Mentor updated IFSC"));
    }

    @Test
    void updatesAndValidatesAllPlatformPolicySettings() {
        AtomicReference<String> storedCommission = new AtomicReference<>("10.0");
        when(platformSettingDAO.findBySettingKey(anyString())).thenReturn(Optional.empty());
        when(platformSettingDAO.save(any())).thenAnswer(inv -> {
            PlatformSettingDO s = inv.getArgument(0);
            if (PaymentAdminService.COMMISSION_PERCENTAGE_KEY.equals(s.getSettingKey())) {
                storedCommission.set(s.getSettingValue());
            }
            return s;
        });

        PlatformSettingsDTO req = PlatformSettingsDTO.builder()
                .commissionPercentage(12.5)
                .gatewayFeePercentage(2.5)
                .escrowHoldHours(48)
                .cancelGraceMinutes(20)
                .maxReschedules(2)
                .maxActiveUnpaidSessions(4)
                .maxStrikes30Days(5)
                .build();
        service.updatePlatformSettings(req);

        verify(platformSettingDAO, times(7)).save(any());
        verify(audit).record(eq("PLATFORM_SETTINGS_UPDATED"), eq(AuditTarget.PLATFORM_SETTING), eq("ALL"), any(), any(), any());

        PlatformSettingsDTO bad = PlatformSettingsDTO.builder().gatewayFeePercentage(40.0).build();
        assertThatThrownBy(() -> service.updatePlatformSettings(bad))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("gatewayFeePercentage");
    }

    @Test
    void waivesMentorPendingDuesAndSettlesLedgerEntries() {
        UserDO mentor = new UserDO();
        mentor.setUserId(77L);
        mentor.setEmailAddress("mentor77@example.com");
        mentor.setFullName("Mentor 77");
        mentor.setPendingDuesAmount(350.0);
        MentorWalletLedgerDO debt = MentorWalletLedgerDO.builder()
                .id(1L).mentor(mentor).entryType("PENALTY_DEBIT").signedAmount(-350.0).settled(false).createdAt(1000L).build();

        when(userDAO.findByEmailAddress("mentor77@example.com")).thenReturn(mentor);
        when(mentorWalletLedgerDAO.findByMentorAndSettledFalseOrderByCreatedAtAsc(mentor)).thenReturn(List.of(debt));
        when(mentorWalletLedgerDAO.findByMentorOrderByCreatedAtDesc(eq(mentor), any())).thenReturn(org.springframework.data.domain.Page.empty());

        var summary = service.waiveMentorDues("mentor77@example.com", new WaiveDuesRequestDTO(null, "Goodwill waiver"));

        assertThat(mentor.getPendingDuesAmount()).isEqualTo(0.0);
        assertThat(debt.isSettled()).isTrue();
        assertThat(summary.getPendingDuesAmount()).isEqualTo(0.0);
        verify(mentorWalletLedgerDAO).save(argThat(e -> "ADMIN_WAIVER_CREDIT".equals(e.getEntryType()) && e.getSignedAmount() == 350.0));
        verify(audit).record(eq("MENTOR_DUES_WAIVED"), eq(AuditTarget.MENTOR_WALLET), eq(77L), any(), any(), eq("Goodwill waiver"));
    }
}
