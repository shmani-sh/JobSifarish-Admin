package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.audit.AdminAuditLogDO;
import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.enums.PaymentPurpose;
import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-stack MockMvc audit of all gateway-dependent admin flows (Cashfree mocked).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AllAdminApisWithGatewayAuditTest {

    private static final String PASS = "Str0ng!Passw0rd";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;

    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;
    @Autowired UserDAO userDAO;
    @Autowired ReportUserDAO reportUserDAO;
    @Autowired RequestedUserForLiveSessionApprovalDAO approvalDAO;
    @Autowired LiveSessionDAO liveSessionDAO;
    @Autowired PaymentDAO paymentDAO;
    @Autowired PaymentAuditLogDAO paymentAuditLogDAO;

    @MockBean CashfreeAdminGateway cashfree;

    private AdminUserModel adminUser;
    private UserDO learner;
    private UserDO mentor;

    @BeforeEach
    void setup() {
        when(cashfree.isConfigured()).thenReturn(true);
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");

        adminUser = adminUserDAO.findByEmailAddressIgnoreCase("gw.admin@test.local").orElseGet(() -> adminUserDAO.save(
                AdminUserModel.builder()
                        .emailAddress("gw.admin@test.local")
                        .fullName("GW Admin")
                        .password(encoder.encode(PASS))
                        .role(AdminRole.ADMIN)
                        .isActive(true)
                        .isUserBlocked(false)
                        .isDeleted(false)
                        .createdAt(System.currentTimeMillis())
                        .build()));

        learner = ensureUser("gw.learner@test.local", "GW Learner", false);
        mentor = ensureUser("gw.mentor@test.local", "GW Mentor", true);
    }

    private UserDO ensureUser(String email, String name, boolean mentorVerified) {
        UserDO existing = userDAO.findByEmailAddress(email);
        if (existing != null) return existing;
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName(name);
        u.setPassword(encoder.encode(PASS));
        u.setUserRole(Role.USER);
        u.setEmailVerified(true);
        u.setMentorVerified(mentorVerified);
        u.setAvailableForSession(mentorVerified);
        return userDAO.save(u);
    }

    private String adminJwt() throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + adminUser.getEmailAddress() + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = om.readTree(res.getResponse().getContentAsString()).path("data");
        return data.path("authorizationToken").asText();
    }

    @Test
    void auditPayoutVerificationAndDisbursement() throws Exception {
        String jwt = adminJwt();
        long pastHold = System.currentTimeMillis() - 60_000L;
        long futureHold = System.currentTimeMillis() + 3_600_000L;

        // 1. Eligible payout -> verify & disburse & duplicate UTR check
        PaymentDO rzpReady = createPayment(learner, mentor, 1000.0, EscrowStatus.PAYOUT_HOLD, DisputeStatus.NONE,
                "CASHFREE", "pay_gw_1", "order_gw_1", pastHold, null);
        when(cashfree.fetchPayment("order_gw_1", "pay_gw_1"))
                .thenReturn(new GatewayPayment("pay_gw_1", "captured", Money.toPaise(1000.0), 0L, "order_gw_1"));

        mvc.perform(get("/api/admin/payment/payouts/" + rzpReady.getPaymentId() + "/verify")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleForPayout").value(true))
                .andExpect(jsonPath("$.data.amountMatches").value(true));

        mvc.perform(post("/api/admin/payment/payouts/" + rzpReady.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-GW-001\",\"payoutMethod\":\"BANK_TRANSFER\",\"remarks\":\"Verified release\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("DISBURSED"))
                .andExpect(jsonPath("$.data.payoutReference").value("UTR-GW-001"));

        // Re-disburse already DISBURSED -> 409
        mvc.perform(post("/api/admin/payment/payouts/" + rzpReady.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-GW-002\",\"payoutMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isConflict());

        // 2. Duplicate UTR on another eligible payment -> 409; amount mismatch -> blocker & 409
        PaymentDO rzpSecond = createPayment(learner, mentor, 500.0, EscrowStatus.PAYOUT_HOLD, DisputeStatus.NONE,
                "CASHFREE", "pay_gw_2", "order_gw_2", pastHold, null);
        when(cashfree.fetchPayment("order_gw_2", "pay_gw_2"))
                .thenReturn(new GatewayPayment("pay_gw_2", "captured", Money.toPaise(500.0), 0L, "order_gw_2"));
        mvc.perform(post("/api/admin/payment/payouts/" + rzpSecond.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-GW-001\",\"payoutMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isConflict());

        // Amount mismatch on gateway -> verify reports eligibleForPayout=false & disburse 409
        when(cashfree.fetchPayment("order_gw_2", "pay_gw_2"))
                .thenReturn(new GatewayPayment("pay_gw_2", "captured", Money.toPaise(450.0), 0L, "order_gw_2"));
        mvc.perform(get("/api/admin/payment/payouts/" + rzpSecond.getPaymentId() + "/verify")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleForPayout").value(false))
                .andExpect(jsonPath("$.data.amountMatches").value(false));
        mvc.perform(post("/api/admin/payment/payouts/" + rzpSecond.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-GW-003\",\"payoutMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isConflict());

        // 3. Future hold period & open abuse report blocker
        UserDO reportedMentor = ensureUser("gw.repmentor@test.local", "Reported Mentor", true);
        reportUserDAO.save(ReportUserDO.builder()
                .reportedByUserDO(learner).reportedToUserDO(reportedMentor)
                .reportType("FRAUD").reportComment("Hold payout").reportTime(System.currentTimeMillis())
                .status("ACTIVE").build());
        PaymentDO rzpBlocked = createPayment(learner, reportedMentor, 700.0, EscrowStatus.PAYOUT_HOLD, DisputeStatus.NONE,
                "CASHFREE", "pay_gw_blk", "order_gw_blk", futureHold, null);
        when(cashfree.fetchPayment("order_gw_blk", "pay_gw_blk"))
                .thenReturn(new GatewayPayment("pay_gw_blk", "captured", Money.toPaise(700.0), 0L, "order_gw_blk"));
        mvc.perform(get("/api/admin/payment/payouts/" + rzpBlocked.getPaymentId() + "/verify")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleForPayout").value(false));
        mvc.perform(post("/api/admin/payment/payouts/" + rzpBlocked.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-GW-BLK\",\"payoutMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isConflict());

        // 4. CANCEL_COMPENSATION_PROCESSING (partial refund already issued)
        PaymentDO compPayment = createPayment(learner, mentor, 1000.0, EscrowStatus.CANCEL_COMPENSATION_PROCESSING, DisputeStatus.NONE,
                "CASHFREE", "pay_comp_1", "order_comp_1", pastHold, null);
        compPayment.setRefundAmount(500.0);
        compPayment.setNetPayoutAmount(450.0);
        compPayment.setPlatformCommissionAmount(50.0);
        paymentDAO.save(compPayment);

        when(cashfree.fetchPayment("order_comp_1", "pay_comp_1"))
                .thenReturn(new GatewayPayment("pay_comp_1", "captured", Money.toPaise(1000.0), Money.toPaise(500.0), "order_comp_1"));
        mvc.perform(get("/api/admin/payment/payouts/" + compPayment.getPaymentId() + "/verify")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentGateway").value("Cashfree"))
                .andExpect(jsonPath("$.data.eligibleForPayout").value(true));
        mvc.perform(post("/api/admin/payment/payouts/" + compPayment.getPaymentId() + "/disburse")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payoutReference\":\"UTR-COMP-001\",\"payoutMethod\":\"UPI\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("DISBURSED"));
    }

    @Test
    void auditRefundsDisputeResolutionAndReconciliationBugs() throws Exception {
        String jwt = adminJwt();

        // 1. Direct refund: gateway returns "initiated" -> REFUND_PENDING, yet AdminAuditLog records "PAYMENT_REFUNDED" and PaymentAuditLogDO actorUserId=null
        PaymentDO pPend = createPayment(learner, mentor, 800.0, EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE,
                "CASHFREE", "pay_rf_1", "order_rf_1", null, null);
        when(cashfree.fetchPayment("order_rf_1", "pay_rf_1"))
                .thenReturn(new GatewayPayment("pay_rf_1", "captured", Money.toPaise(800.0), 0L, "order_rf_1"));
        when(cashfree.refund(eq("order_rf_1"), eq(Money.toPaise(800.0)), eq("adm-" + pPend.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("rfnd_pend_gw_1", "pending", Money.toPaise(800.0)));

        mvc.perform(post("/api/admin/payment/transactions/" + pPend.getPaymentId() + "/refund")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Learner requested cancel\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUND_PENDING"))
                .andExpect(jsonPath("$.data.refundId").value("rfnd_pend_gw_1"));

        List<PaymentAuditLogDO> pendPayLogs = paymentAuditLogDAO.findByPaymentIdOrderByCreatedAtAsc(pPend.getPaymentId());
        assertThat(pendPayLogs).hasSize(1);
        assertThat(pendPayLogs.get(0).getActorUserId()).isEqualTo(adminUser.getAdminId());

        // Reconcile pending -> processed
        when(cashfree.fetchRefund("order_rf_1", "rfnd_pend_gw_1"))
                .thenReturn(new GatewayRefund("rfnd_pend_gw_1", "processed", Money.toPaise(800.0)));
        mvc.perform(post("/api/admin/payment/transactions/" + pPend.getPaymentId() + "/reconcile-refund")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refundStatus").value("PROCESSED"));

        // 2. Direct refund when gateway immediately fails: status becomes REFUND_FAILED and audit writes PAYMENT_REFUND_FAILED
        PaymentDO pFail = createPayment(learner, mentor, 600.0, EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE,
                "CASHFREE", "pay_rf_fail", "order_rf_fail", null, null);
        when(cashfree.fetchPayment("order_rf_fail", "pay_rf_fail"))
                .thenReturn(new GatewayPayment("pay_rf_fail", "captured", Money.toPaise(600.0), 0L, "order_rf_fail"));
        when(cashfree.refund(eq("order_rf_fail"),
                eq(Money.toPaise(600.0)), eq("adm-" + pFail.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("RFND_FAIL_1", "failed", Money.toPaise(600.0)));

        mvc.perform(post("/api/admin/payment/transactions/" + pFail.getPaymentId() + "/refund")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Testing failed refund\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUND_FAILED"));

        List<AdminAuditLogDO> adminLogs = auditLogDAO.findAll().stream()
                .filter(a -> String.valueOf(pFail.getPaymentId()).equals(a.getTargetId()))
                .toList();
        assertThat(adminLogs).anyMatch(a -> "PAYMENT_REFUND_FAILED".equals(a.getAction()));

        // Retrying REFUND_FAILED sends a distinct retry receipt "adm-{id}-r..." instead of duplicate static refId
        when(cashfree.refund(eq("order_rf_fail"),
                eq(Money.toPaise(600.0)), argThat(r -> r != null && r.startsWith("adm-" + pFail.getPaymentId() + "-r")), anyString()))
                .thenReturn(new GatewayRefund("RFND_RETRY_1", "processed", Money.toPaise(600.0)));
        mvc.perform(post("/api/admin/payment/transactions/" + pFail.getPaymentId() + "/refund")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Retry after failure\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUNDED"));

        // Reconcile pending -> failed
        PaymentDO pRefundPend = createPayment(learner, mentor, 400.0, EscrowStatus.REFUND_PENDING, DisputeStatus.NONE,
                "CASHFREE", "pay_rp", "order_rp", null, null);
        pRefundPend.setRefundId("rfnd_rp");
        paymentDAO.save(pRefundPend);
        when(cashfree.fetchRefund("order_rp", "rfnd_rp"))
                .thenReturn(new GatewayRefund("rfnd_rp", "failed", Money.toPaise(400.0)));
        mvc.perform(post("/api/admin/payment/transactions/" + pRefundPend.getPaymentId() + "/reconcile-refund")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUND_FAILED"));

        // 3. FIXED: resolveDispute(REFUND_TO_LEARNER) when refund fails IMMEDIATELY keeps dispute RAISED (not RESOLVED_REFUNDED),
        //    then resolves cleanly when retried and processed!
        PaymentDO pDispFail = createPayment(learner, mentor, 900.0, EscrowStatus.DISPUTED_ON_HOLD, DisputeStatus.RAISED,
                "CASHFREE", "pay_disp_fail", "order_disp_fail", null, "Mentor no-show");
        when(cashfree.fetchPayment("order_disp_fail", "pay_disp_fail"))
                .thenReturn(new GatewayPayment("pay_disp_fail", "captured", Money.toPaise(900.0), 0L, "order_disp_fail"));
        when(cashfree.refund(eq("order_disp_fail"), eq(Money.toPaise(900.0)), eq("adm-" + pDispFail.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("rfnd_disp_fail", "failed", Money.toPaise(900.0)));

        mvc.perform(post("/api/admin/payment/disputes/" + pDispFail.getPaymentId() + "/resolve")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REFUND_TO_LEARNER\",\"adminNotes\":\"Learner waited 30m\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUND_FAILED"))
                .andExpect(jsonPath("$.data.disputeStatus").value("RAISED"));

        when(cashfree.refund(eq("order_disp_fail"), eq(Money.toPaise(900.0)),
                argThat(r -> r != null && r.startsWith("adm-" + pDispFail.getPaymentId() + "-r")), anyString()))
                .thenReturn(new GatewayRefund("rfnd_disp_retry", "processed", Money.toPaise(900.0)));
        mvc.perform(post("/api/admin/payment/disputes/" + pDispFail.getPaymentId() + "/resolve")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REFUND_TO_LEARNER\",\"adminNotes\":\"Retried refund\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.disputeStatus").value("RESOLVED_REFUNDED"));
    }

    @Test
    void auditSessionCancellationUserBlockAndMentorRevokeWithGatewayRefunds() throws Exception {
        String jwt = adminJwt();
        long futureStart = System.currentTimeMillis() + 7_200_000L;

        // 1. Direct session cancel on captured gateway payment
        PaymentDO pSess = createPayment(learner, mentor, 500.0, EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE,
                "CASHFREE", "pay_sess_gw", "order_sess_gw", null, null);
        LiveSessionDO sess = liveSessionDAO.save(LiveSessionDO.builder()
                .provider(mentor).learner(learner).createdBy(learner).topic("Direct Cancel Session")
                .scheduledStartTime(futureStart).scheduledEndTime(futureStart + 3_600_000L)
                .durationMinutes(60).ratePerMinute(10.0).totalAmount(500.0)
                .status(SessionStatus.CONFIRMED).payment(pSess).createdAt(System.currentTimeMillis()).build());
        when(cashfree.fetchPayment("order_sess_gw", "pay_sess_gw"))
                .thenReturn(new GatewayPayment("pay_sess_gw", "captured", Money.toPaise(500.0), 0L, "order_sess_gw"));
        when(cashfree.refund(eq("order_sess_gw"), eq(Money.toPaise(500.0)), eq("adm-" + pSess.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("rfnd_sess_gw", "processed", Money.toPaise(500.0)));

        mvc.perform(patch("/api/admin/sessions/" + HashIdUtil.encode(sess.getSessionId()) + "/status")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"remarks\":\"Admin cancelling paid session\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUNDED"));

        // 2. Mentor revoke with upcoming paid session -> cancels session & issues refund
        UserDO mentorToRevoke = ensureUser("gw.revmentor@test.local", "Revoke Mentor", true);
        RequestedUserForLiveSessionApprovalDO approval = approvalDAO.save(RequestedUserForLiveSessionApprovalDO.builder()
                .requestedUserDO(mentorToRevoke).status("APPROVED").proposedRatePerMinute(20.0)
                .requestedTime(System.currentTimeMillis()).build());
        PaymentDO pRev = createPayment(learner, mentorToRevoke, 600.0, EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE,
                "CASHFREE", "pay_rev_gw", "order_rev_gw", null, null);
        LiveSessionDO revSess = liveSessionDAO.save(LiveSessionDO.builder()
                .provider(mentorToRevoke).learner(learner).createdBy(learner).topic("Revoked Mentor Session")
                .scheduledStartTime(futureStart).scheduledEndTime(futureStart + 3_600_000L)
                .durationMinutes(30).ratePerMinute(20.0).totalAmount(600.0)
                .status(SessionStatus.CONFIRMED).payment(pRev).createdAt(System.currentTimeMillis()).build());
        when(cashfree.fetchPayment("order_rev_gw", "pay_rev_gw"))
                .thenReturn(new GatewayPayment("pay_rev_gw", "captured", Money.toPaise(600.0), 0L, "order_rev_gw"));
        when(cashfree.refund(eq("order_rev_gw"), eq(Money.toPaise(600.0)), eq("adm-" + pRev.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("rfnd_rev_gw", "processed", Money.toPaise(600.0)));

        mvc.perform(post("/api/admin/mentor/verifications/" + HashIdUtil.encode(approval.getRequestedId()) + "/revoke")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Compliance breach\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));
        assertThat(liveSessionDAO.findById(revSess.getSessionId()).orElseThrow().getStatus()).isEqualTo(SessionStatus.CANCELLED);
        assertThat(paymentDAO.findById(pRev.getPaymentId()).orElseThrow().getEscrowStatus()).isEqualTo(EscrowStatus.REFUNDED);

        // 3. Report SUSPEND_USER with upcoming paid session -> blocks user, cancels session & refunds
        UserDO badUser = ensureUser("gw.baduser@test.local", "Bad User", false);
        PaymentDO pSusp = createPayment(badUser, mentor, 400.0, EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE,
                "CASHFREE", "pay_susp_gw", "order_susp_gw", null, null);
        LiveSessionDO suspSess = liveSessionDAO.save(LiveSessionDO.builder()
                .provider(mentor).learner(badUser).createdBy(badUser).topic("Suspended User Session")
                .scheduledStartTime(futureStart).scheduledEndTime(futureStart + 1_800_000L)
                .durationMinutes(30).ratePerMinute(15.0).totalAmount(400.0)
                .status(SessionStatus.CONFIRMED).payment(pSusp).createdAt(System.currentTimeMillis()).build());
        ReportUserDO rep = reportUserDAO.save(ReportUserDO.builder()
                .reportedByUserDO(mentor).reportedToUserDO(badUser)
                .reportType("ABUSE").reportComment("Threats").reportTime(System.currentTimeMillis())
                .status("ACTIVE").build());
        when(cashfree.fetchPayment("order_susp_gw", "pay_susp_gw"))
                .thenReturn(new GatewayPayment("pay_susp_gw", "captured", Money.toPaise(400.0), 0L, "order_susp_gw"));
        when(cashfree.refund(eq("order_susp_gw"), eq(Money.toPaise(400.0)), eq("adm-" + pSusp.getPaymentId()), anyString()))
                .thenReturn(new GatewayRefund("rfnd_susp_gw", "processed", Money.toPaise(400.0)));

        mvc.perform(patch("/api/admin/reports/" + HashIdUtil.encode(rep.getReportUserId()) + "/decision")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SUSPEND_USER\",\"adminRemarks\":\"Confirmed abuse\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionAction").value("SUSPENDED"));
        assertThat(userDAO.findById(badUser.getUserId()).orElseThrow().isUserBlocked()).isTrue();
        assertThat(liveSessionDAO.findById(suspSess.getSessionId()).orElseThrow().getStatus()).isEqualTo(SessionStatus.CANCELLED);
        assertThat(paymentDAO.findById(pSusp.getPaymentId()).orElseThrow().getEscrowStatus()).isEqualTo(EscrowStatus.REFUNDED);
    }

    private PaymentDO createPayment(UserDO by, UserDO to, double amount,
                                    EscrowStatus escrow, DisputeStatus dispute, String gatewayName,
                                    String txnId, String orderId, Long expectedPayoutDate, String disputeReason) {
        PaymentDO p = new PaymentDO();
        p.setPaymentByUserDO(by);
        p.setPaymentReceivedUserDO(to);
        p.setPaymentAmount(amount);
        p.setSessionBaseAmount(amount);
        p.setPaymentStatus("SUCCESS");
        p.setEscrowStatus(escrow);
        p.setDispute(dispute);
        p.setDisputeReason(disputeReason);
        p.setPaymentGateway(gatewayName);
        p.setTransactionId(txnId);
        p.setOrderId(orderId);
        p.setPaymentPurpose(PaymentPurpose.LIVE_SESSION);
        p.setPaymentTime(System.currentTimeMillis() - 10_000L);
        p.setExpectedPayoutDate(expectedPayoutDate);
        return paymentDAO.save(p);
    }
}
