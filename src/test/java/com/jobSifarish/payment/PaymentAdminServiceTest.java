package com.jobSifarish.payment;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dao.PlatformSettingDAO;
import com.jobSifarish.payment.dto.DisputeResolutionRequestDTO;
import com.jobSifarish.payment.dto.PayoutDisbursementRequestDTO;
import com.jobSifarish.payment.dto.RefundRequestDTO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.gateway.PaymentGateway;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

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

    @InjectMocks PaymentAdminService service;

    private PaymentDO payment;

    @BeforeEach
    void setUp() {
        UserDO admin = new UserDO();
        admin.setUserId(1L);
        admin.setEmailAddress("admin@example.com");
        admin.setUserRole(Role.ADMIN);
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
}
