package com.jobSifarish.payment.service.impl;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.dao.*;
import com.jobSifarish.payment.dao.projection.PaymentStatusTotals;
import com.jobSifarish.payment.dao.projection.RefundTotals;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.entity.*;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway;
import com.jobSifarish.payment.gateway.PaymentGateway;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
// import com.jobSifarish.payment.gateway.PaytmAdminGateway;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dao.projection.CountAndAmount;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.specification.PaymentSpecifications;
import com.jobSifarish.specification.UserReportSpecifications;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * All administrative money operations. Rules enforced here:
 * <ul>
 *   <li>every state-changing method loads the payment with a row lock ({@code SELECT ... FOR UPDATE});</li>
 *   <li>state transitions follow {@link EscrowStatus}; anything else is refused with 409;</li>
 *   <li>refunds are executed through the gateway that took the payment (Cashfree) and only marked REFUNDED when the gateway confirms;</li>
 *   <li>payouts are never automatic: an admin verifies the payment at the gateway and records the real
 *       bank/UPI transfer reference, which must be unique;</li>
 *   <li>every change writes an audit entry in the same transaction.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentAdminServiceImpl implements PaymentAdminService {

    private final PaymentDAO paymentDAO;
    private final PlatformSettingDAO platformSettingDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final UserDAO userDAO;
    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // private final PaymentGateway gateway;
    private final AdminAuditService audit;
    private final CurrentAdmin currentAdmin;
    private final NotificationEventPublisher notifications;

    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // @Autowired(required = false)
    // private PaytmAdminGateway paytmGateway;
    @Autowired(required = false)
    private CashfreeAdminGateway cashfreeGateway;
    @Autowired(required = false)
    private PaymentAuditLogDAO paymentAuditLogDAO;
    @Autowired(required = false)
    private MentorPayoutAccountDAO mentorPayoutAccountDAO;
    @Autowired(required = false)
    private MentorWalletLedgerDAO mentorWalletLedgerDAO;
    @Autowired(required = false)
    private ReportUserDAO reportUserDAO;

    /** Payout hold when no admin has saved one: same env value and default (72) as the user backend. */
    @Value("${app.escrow.hold-hours:72}")
    private int defaultEscrowHoldHours = 72;
    @Value("${app.payment.gateway-fee-percentage:2.36}")
    private double defaultGatewayFeePct = 2.36;
    @Value("${app.session.cancel-grace-minutes:15}")
    private int defaultCancelGraceMinutes = 15;
    @Value("${app.session.max-reschedules:1}")
    private int defaultMaxReschedules = 1;
    @Value("${app.session.max-active-unpaid:3}")
    private int defaultMaxActiveUnpaid = 3;
    @Value("${app.session.max-strikes-30d:3}")
    private int defaultMaxStrikes30d = 3;

    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // @Override
    // public void setPaytmGateway(PaytmAdminGateway paytmGateway) {
    //     this.paytmGateway = paytmGateway;
    // }

    // =====================================================================================
    // READ: transactions, overview, queues
    // =====================================================================================

    @Override
    @Transactional(readOnly = true)
    public PaymentCriteria transactionCriteria(String escrowStatus, String disputeStatus, String query, ReportPeriod paidIn,
                                               Long mentorUserId, Long learnerUserId, String gateway,
                                               java.util.Set<com.jobSifarish.payment.report.PaymentOutcome> outcomes) {
        return new PaymentCriteria(parseEscrowFilter(escrowStatus), parseDisputeFilter(disputeStatus), query,
                paidIn == null ? null : paidIn.fromMillis(), paidIn == null ? null : paidIn.toMillis(),
                mentorUserId, learnerUserId, gateway, outcomes);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminPaymentItemDTO> listTransactions(PaymentCriteria criteria, int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.by(Sort.Direction.DESC, "paymentTime"));
        return paymentDAO.findAll(PaymentSpecifications.matching(criteria), pageable).map(this::toItem);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPaymentItemDTO getTransaction(Long paymentId) {
        return toItem(load(paymentId));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPaymentOverviewDTO overview() {
        double inEscrow = 0, processing = 0, disbursedNet = 0, disputed = 0, refundPending = 0, refundFailed = 0;
        int inEscrowCount = 0, processingCount = 0, disbursedCount = 0, disputedCount = 0, refundPendingCount = 0, refundFailedCount = 0;
        double grossVolume = 0, commissionEarned = 0, commissionPending = 0, gatewayCharges = 0;

        for (PaymentStatusTotals row : paymentDAO.aggregateByStatus()) {
            EscrowStatus status = EscrowStatus.fromDb(row.getReceivingStatus());
            String paymentStatus = row.getPaymentStatus();
            int count = row.getTotal().intValue();
            double gross = row.getGross().doubleValue();
            double commission = row.getCommission().doubleValue();
            double net = row.getNet().doubleValue();
            double gwCharge = row.getGatewayCharges() != null ? row.getGatewayCharges().doubleValue() : 0.0;

            boolean captured = paymentStatus != null && PaymentDO.CAPTURED_STATUSES.contains(paymentStatus);
            switch (status) {
                case REFUND_PENDING -> { refundPending += gross; refundPendingCount += count; }
                case REFUND_FAILED -> { refundFailed += gross; refundFailedCount += count; }
                case REFUNDED, UNKNOWN -> { /* reported separately / ignored */ }
                default -> {
                    if (!captured) {
                        continue; // order created but learner never paid: not platform money
                    }
                    grossVolume += gross;
                    gatewayCharges += gwCharge;
                    switch (status) {
                        case HELD_IN_ESCROW -> { inEscrow += gross; inEscrowCount += count; commissionPending += commission; }
                        case PAYOUT_HOLD, CANCEL_COMPENSATION_PROCESSING, PAYOUT_INITIATED, PAYOUT_FAILED, PAYOUT_REVERSED -> {
                            processing += net; processingCount += count; commissionPending += commission;
                        }
                        case DISPUTED_ON_HOLD -> { disputed += gross; disputedCount += count; commissionPending += commission; }
                        case DISBURSED -> { disbursedNet += net; disbursedCount += count; commissionEarned += commission; }
                        default -> { }
                    }
                }
            }
        }

        double refunded = 0;
        int refundedCount = 0;
        for (RefundTotals row : paymentDAO.refundTotals()) {
            if (EscrowStatus.fromDb(row.getReceivingStatus()) == EscrowStatus.REFUNDED) {
                refundedCount += row.getTotal().intValue();
                refunded += row.getAmount().doubleValue();
            }
        }

        CountAndAmount pending = liveSessionDAO.sumAwaitingPayment(List.of(SessionStatus.REQUESTED, SessionStatus.ACCEPTED));
        int pendingCount = pending == null || pending.getTotal() == null ? 0 : pending.getTotal().intValue();
        double pendingAmount = pending == null || pending.getAmount() == null ? 0 : pending.getAmount().doubleValue();

        double received = inEscrow + processing + disputed; // money currently held by the platform
        Double pendingDues = userDAO.sumPendingDues();
        long mentorsWithDues = userDAO.countUsersWithPendingDues();

        return AdminPaymentOverviewDTO.builder()
                .paymentReceived(metric(received, inEscrowCount + processingCount + disputedCount,
                        "Captured learner payments currently held by the platform (escrow, payout hold, disputed)"))
                .paymentProcessed(metric(processing, processingCount,
                        "Net mentor payouts of completed sessions in the post-session hold / awaiting admin release"))
                .paymentCompleted(metric(disbursedNet, disbursedCount, "Net mentor payouts released with a verified transfer reference"))
                .paymentPending(metric(pendingAmount, pendingCount, "Bookings awaiting learner payment"))
                .paymentDisputed(metric(disputed, disputedCount, "Payments frozen by a learner dispute"))
                .refundPending(metric(refundPending, refundPendingCount, "Refunds requested at payment gateway, awaiting confirmation"))
                .refunded(metric(refunded, refundedCount, "Refunds confirmed by payment gateway"))
                .refundFailed(metric(refundFailed, refundFailedCount, "Refunds rejected by payment gateway; retry or handle manually"))
                .paymentReceivedAmount(Money.round(received))
                .paymentReceivedCount(inEscrowCount + processingCount + disputedCount)
                .paymentProcessedAmount(Money.round(processing))
                .paymentProcessedCount(processingCount)
                .paymentCompletedAmount(Money.round(disbursedNet))
                .paymentCompletedCount(disbursedCount)
                .paymentPendingAmount(Money.round(pendingAmount))
                .paymentPendingCount(pendingCount)
                .totalGrossVolume(Money.round(grossVolume))
                .totalPlatformCommissionEarned(Money.round(commissionEarned))
                .totalPlatformCommissionPending(Money.round(commissionPending))
                .totalNetDisbursed(Money.round(disbursedNet))
                .totalGatewayChargesCollected(Money.round(gatewayCharges))
                .totalMentorPendingDues(Money.round(pendingDues == null ? 0.0 : pendingDues))
                .mentorsWithPendingDuesCount(mentorsWithDues)
                .currency("INR")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminPaymentItemDTO> listEligiblePayouts(int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.unsorted());
        return paymentDAO.findEligiblePayouts(System.currentTimeMillis(), PaymentDO.CAPTURED_STATUSES, pageable)
                .map(this::toItem);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DisputedPaymentItemDTO> listDisputes(int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.unsorted());
        Page<PaymentDO> result = paymentDAO.findDisputedPayments(pageable);

        Map<Long, String> topics = sessionTopics(result.getContent());
        return result.map(p -> DisputedPaymentItemDTO.builder()
                .paymentId(p.getPaymentId())
                .sessionId(p.getReferenceId())
                .topic(topics.getOrDefault(p.getPaymentId(), "Mentorship Session"))
                .learnerEmail(p.getPaymentByUserDO() != null ? p.getPaymentByUserDO().getEmailAddress() : null)
                .learnerName(p.getPaymentByUserDO() != null ? p.getPaymentByUserDO().getFullName() : null)
                .mentorEmail(p.getPaymentReceivedUserDO() != null ? p.getPaymentReceivedUserDO().getEmailAddress() : null)
                .mentorName(p.getPaymentReceivedUserDO() != null ? p.getPaymentReceivedUserDO().getFullName() : null)
                .sessionBaseAmount(p.getSessionBaseAmount())
                .learnerGatewayCharge(p.getLearnerGatewayCharge())
                .paymentGateway(p.getPaymentGateway())
                .paymentAmount(p.getPaymentAmount())
                .platformCommissionAmount(commissionOf(p))
                .netPayoutAmount(netOf(p))
                .disputeStatus(p.getDispute().name())
                .disputeReason(p.getDisputeReason())
                .paymentReceivingStatus(p.getEscrowStatus().name())
                .paymentTime(p.getPaymentTime())
                .expectedPayoutDate(p.getExpectedPayoutDate())
                .build());
    }

    // =====================================================================================
    // GATEWAY VERIFICATION + PAYOUT
    // =====================================================================================

    /** Read-only pre-check the admin runs before transferring money to a mentor. */
    @Override
    @Transactional(readOnly = true)
    public GatewayVerificationDTO verifyForPayout(Long paymentId) {
        PaymentDO payment = load(paymentId);
        List<String> blockers = payoutBlockers(payment, System.currentTimeMillis());
        String gatewayId = gatewayPaymentId(payment);
        String gwName = gatewayLabel(payment);
        GatewayPayment live = null;
        if (gatewayId == null) {
            blockers.add("No " + gwName + " payment id recorded for this payment");
        } else {
            live = fetchLivePayment(payment, gatewayId);
            blockers.addAll(gatewayBlockers(payment, live));
        }
        return GatewayVerificationDTO.builder()
                .paymentId(paymentId)
                .paymentGateway(gwName)
                .orderId(payment.getOrderId())
                .gatewayPaymentId(gatewayId)
                .gatewayStatus(live != null ? live.status() : null)
                .gatewayAmount(live != null ? Money.fromPaise(live.amountPaise()) : null)
                .gatewayAmountRefunded(live != null ? Money.fromPaise(live.amountRefundedPaise()) : null)
                .recordedAmount(payment.getPaymentAmount())
                .expectedNetPayout(netOf(payment))
                .amountMatches(live != null && live.amountPaise() == Money.toPaise(payment.getPaymentAmount()))
                .eligibleForPayout(blockers.isEmpty())
                .blockers(blockers)
                .build();
    }

    /**
     * Records a mentor payout the admin has actually transferred. Re-verifies everything under a row lock,
     * including the live gateway payment, so a payment that was refunded/charged back cannot be paid out.
     */
    @Override
    @Transactional
    public AdminPaymentItemDTO disbursePayout(Long paymentId, PayoutDisbursementRequestDTO request) {
        AdminUserModel admin = currentAdmin.get();
        PaymentDO payment = lock(paymentId);
        long now = System.currentTimeMillis();

        if (payment.getEscrowStatus() == EscrowStatus.DISBURSED) {
            throw BusinessException.conflict("Payout already disbursed on " + new Date(payment.getDisbursedAt() == null ? 0 : payment.getDisbursedAt())
                    + " with reference " + payment.getPayoutTransactionId());
        }
        List<String> blockers = payoutBlockers(payment, now);
        if (!blockers.isEmpty()) {
            throw BusinessException.conflict("Payout cannot be released: " + String.join("; ", blockers));
        }
        String gatewayId = gatewayPaymentId(payment);
        if (gatewayId == null) {
            throw BusinessException.conflict("Payout cannot be released: no " + gatewayLabel(payment) + " payment id recorded for this payment");
        }
        List<String> gatewayIssues = gatewayBlockers(payment, fetchLivePayment(payment, gatewayId));
        if (!gatewayIssues.isEmpty()) {
            throw BusinessException.conflict("Gateway verification failed: " + String.join("; ", gatewayIssues));
        }
        String reference = request.getPayoutReference().trim();
        if (paymentDAO.existsByPayoutTransactionId(reference)) {
            throw BusinessException.conflict("Transfer reference " + reference + " is already recorded on another payout");
        }

        double commission = commissionOf(payment);
        double net = netOf(payment);
        Map<String, Object> before = snapshotOf(payment);

        payment.setPlatformCommissionAmount(commission);
        payment.setNetPayoutAmount(net);
        payment.setEscrowStatus(EscrowStatus.DISBURSED);
        payment.setDisbursedAt(now);
        payment.setPayoutTransactionId(reference);
        payment.setPayoutMethod(request.getPayoutMethod());
        payment.setPayoutApprovedBy(admin.getEmailAddress());
        payment.setPayoutRemarks(trim(request.getRemarks()));
        payment.setPayoutFailureReason(null);

        audit.record("PAYOUT_DISBURSED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), request.getRemarks());
        recordPaymentAudit(payment, admin.getAdminId(), admin.getRole().name(), "PAYOUT_DISBURSED",
                before.get("escrowStatus") != null ? String.valueOf(before.get("escrowStatus")) : null,
                EscrowStatus.DISBURSED.dbValue(), net, request.getRemarks());
        notify(payment.getPaymentReceivedUserDO(), NotificationType.PAYMENT_DISBURSED, paymentId,
                "Your payout of ₹" + format(net) + " has been transferred (reference " + reference + ").");
        return toItem(payment);
    }

    /** Moves a failed/reversed automated payout back to PAYOUT_HOLD so tonight's batch or manual disburse can process it. */
    @Override
    @Transactional
    public AdminPaymentItemDTO requeueFailedPayout(Long paymentId, String remarks) {
        AdminUserModel admin = currentAdmin.get();
        PaymentDO payment = lock(paymentId);
        EscrowStatus status = payment.getEscrowStatus();
        if (status != EscrowStatus.PAYOUT_FAILED && status != EscrowStatus.PAYOUT_REVERSED) {
            throw BusinessException.conflict("Only PAYOUT_FAILED or PAYOUT_REVERSED payments can be requeued (current: " + status + ")");
        }
        Map<String, Object> before = snapshotOf(payment);
        String prevRaw = payment.getPaymentReceivingStatus();
        payment.setEscrowStatus(EscrowStatus.PAYOUT_HOLD);
        payment.setPayoutFailureReason(null);
        if (payment.getExpectedPayoutDate() == null) {
            payment.setExpectedPayoutDate(System.currentTimeMillis());
        }
        audit.record("PAYOUT_REQUEUED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), remarks);
        recordPaymentAudit(payment, admin.getAdminId(), admin.getRole().name(), "PAYOUT_REQUEUED",
                prevRaw, EscrowStatus.PAYOUT_HOLD.dbValue(), netOf(payment), remarks);
        return toItem(payment);
    }

    // =====================================================================================
    // DISPUTES + REFUNDS
    // =====================================================================================

    @Override
    @Transactional
    public AdminPaymentItemDTO resolveDispute(Long paymentId, DisputeResolutionRequestDTO request) {
        PaymentDO payment = lock(paymentId);
        if (payment.getDispute() != DisputeStatus.RAISED && payment.getEscrowStatus() != EscrowStatus.DISPUTED_ON_HOLD) {
            throw BusinessException.conflict("Payment has no open dispute (dispute status: " + payment.getDispute() + ")");
        }
        Map<String, Object> before = snapshotOf(payment);
        String notes = request.getAdminNotes().trim();

        AdminUserModel actor = safeActor();
        Long actorId = actor != null ? actor.getAdminId() : null;
        String actorRole = actor != null && actor.getRole() != null ? actor.getRole().name() : "ADMIN";

        if ("RELEASE_TO_MENTOR".equals(request.getDecision())) {
            if (!payment.isCaptured()) {
                throw BusinessException.conflict("Learner payment is not captured (status " + payment.getPaymentStatus() + ")");
            }
            payment.setDispute(DisputeStatus.RESOLVED);
            payment.setDisputeReason(appendOutcome(payment.getDisputeReason(), "RESOLVED IN FAVOR OF MENTOR"));
            payment.setEscrowStatus(EscrowStatus.PAYOUT_HOLD);
            if (payment.getExpectedPayoutDate() == null) {
                payment.setExpectedPayoutDate(System.currentTimeMillis());
            }
            audit.record("DISPUTE_RELEASED_TO_MENTOR", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), notes);
            recordPaymentAudit(payment, actorId, actorRole, "DISPUTE_RELEASED_TO_MENTOR",
                    DisputeStatus.RAISED.name(), DisputeStatus.RESOLVED.name(), payment.getPaymentAmount(), notes);
            notify(payment.getPaymentReceivedUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "The dispute on your session was resolved in your favour. The payout will be released after admin verification.");
            notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "Your dispute was reviewed and not upheld. Reason: " + notes);
        } else {
            payment.setCancelledByRole("ADMIN");
            issueRefund(payment, notes);
            if (payment.getEscrowStatus() == EscrowStatus.REFUND_FAILED) {
                // Keep dispute RAISED so the dispute queue & retry queue reflect the failed refund accurately.
                payment.setDispute(DisputeStatus.RAISED);
                audit.record("DISPUTE_REFUND_FAILED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), notes);
                recordPaymentAudit(payment, actorId, actorRole, "DISPUTE_REFUND_FAILED",
                        DisputeStatus.RAISED.name(), DisputeStatus.RAISED.name(), payment.getRefundAmount(), notes);
            } else {
                payment.setDispute(DisputeStatus.RESOLVED_REFUNDED);
                payment.setDisputeReason(appendOutcome(payment.getDisputeReason(), "REFUNDED TO LEARNER"));
                audit.record("DISPUTE_REFUNDED_TO_LEARNER", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), notes);
                recordPaymentAudit(payment, actorId, actorRole, "DISPUTE_REFUNDED_TO_LEARNER",
                        DisputeStatus.RAISED.name(), DisputeStatus.RESOLVED_REFUNDED.name(), payment.getRefundAmount(), notes);
                notify(payment.getPaymentReceivedUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                        "The learner's dispute was upheld and the session payment was refunded. Reason: " + notes);
            }
        }
        return toItem(payment);
    }

    /** Admin-initiated full refund (goodwill, duplicate charge, mentor no-show...). */
    @Override
    @Transactional
    public AdminPaymentItemDTO refundPayment(Long paymentId, RefundRequestDTO request) {
        PaymentDO payment = lock(paymentId);
        Map<String, Object> before = snapshotOf(payment);
        issueRefund(payment, request.getReason().trim());
        String auditAction = switch (payment.getEscrowStatus()) {
            case REFUNDED -> "PAYMENT_REFUNDED";
            case REFUND_FAILED -> "PAYMENT_REFUND_FAILED";
            default -> "PAYMENT_REFUND_INITIATED";
        };
        audit.record(auditAction, AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), request.getReason());
        return toItem(payment);
    }

    /**
     * Moves the payment of a session the admin marked COMPLETED into the post-session payout hold.
     * Deliberately not {@code @Transactional}: it always runs inside the caller's transaction.
     */
    @Override
    public void startPayoutHold(LiveSessionDO session) {
        if (session.getPayment() == null) {
            return;
        }
        PaymentDO payment = lock(session.getPayment().getPaymentId());
        if (payment.getEscrowStatus() != EscrowStatus.HELD_IN_ESCROW || !payment.isCaptured()) {
            return;
        }
        long holdHours = Math.max(1L, getIntSetting(ESCROW_HOLD_HOURS_KEY, defaultEscrowHoldHours));
        Map<String, Object> before = snapshotOf(payment);
        payment.setEscrowStatus(EscrowStatus.PAYOUT_HOLD);
        payment.setExpectedPayoutDate(System.currentTimeMillis() + holdHours * 3_600_000L);
        payment.setPlatformCommissionAmount(commissionOf(payment));
        payment.setNetPayoutAmount(netOf(payment));
        AdminUserModel actor = safeActor();
        Long actorId = actor != null ? actor.getAdminId() : null;
        String actorRole = actor != null && actor.getRole() != null ? actor.getRole().name() : "ADMIN";
        audit.record("PAYOUT_HOLD_STARTED", AuditTarget.PAYMENT, payment.getPaymentId(), before, snapshotOf(payment),
                "Session " + session.getSessionId() + " marked completed by admin");
        recordPaymentAudit(payment, actorId, actorRole, "PAYOUT_HOLD_STARTED",
                EscrowStatus.HELD_IN_ESCROW.dbValue(), EscrowStatus.PAYOUT_HOLD.dbValue(), payment.getNetPayoutAmount(), "Admin completed session");
    }

    /**
     * Refund used when an admin cancels a paid session or suspends an account. Returns false when there is
     * nothing to refund (no captured payment) or when the refund failed at the gateway. Deliberately not
     * {@code @Transactional}: it runs inside the caller's transaction, and a gateway error here must not mark
     * that whole transaction rollback-only.
     */
    @Override
    public boolean refundForCancelledSession(LiveSessionDO session, String reason) {
        if (session.getPayment() == null) {
            return false;
        }
        PaymentDO payment = lock(session.getPayment().getPaymentId());
        if (!payment.isCaptured() && payment.getEscrowStatus() != EscrowStatus.REFUND_FAILED) {
            return false;
        }
        Map<String, Object> before = snapshotOf(payment);
        payment.setCancelledByRole("ADMIN");
        issueRefund(payment, reason);
        boolean failed = payment.getEscrowStatus() == EscrowStatus.REFUND_FAILED;
        audit.record(failed ? "PAYMENT_REFUND_FAILED_SESSION_CANCELLED" : "PAYMENT_REFUNDED_SESSION_CANCELLED",
                AuditTarget.PAYMENT, payment.getPaymentId(), before, snapshotOf(payment), reason);
        return !failed;
    }

    /** Manual trigger for admins to immediately reconcile a REFUND_PENDING payment with Cashfree. */
    @Override
    @Transactional
    public AdminPaymentItemDTO manualReconcileRefund(Long paymentId) {
        reconcileRefund(paymentId);
        return toItem(load(paymentId));
    }

    /** Called by the reconciliation scheduler for each REFUND_PENDING payment. */
    @Override
    @Transactional
    public void reconcileRefund(Long paymentId) {
        PaymentDO payment = lock(paymentId);
        if (payment.getEscrowStatus() != EscrowStatus.REFUND_PENDING || payment.getRefundId() == null) {
            return;
        }
        String gatewayId = gatewayPaymentId(payment);
        if (gatewayId == null) {
            return;
        }
        GatewayRefund refund = fetchGatewayRefund(payment, gatewayId, payment.getRefundId());
        Map<String, Object> before = snapshotOf(payment);
        String gwName = gatewayLabel(payment);
        if (refund.isProcessed()) {
            markRefunded(payment);
            audit.recordSystem("REFUND_CONFIRMED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment),
                    gwName + " refund " + refund.id() + " processed");
            recordPaymentAudit(payment, null, "SYSTEM", "REFUND_PROCESSED",
                    EscrowStatus.REFUND_PENDING.dbValue(), EscrowStatus.REFUNDED.dbValue(), payment.getRefundAmount(), refund.id());
            notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "Your refund of ₹" + format(payment.getRefundAmount()) + " has been processed to your original payment method.");
        } else if (refund.isFailed()) {
            payment.setEscrowStatus(EscrowStatus.REFUND_FAILED);
            payment.setRefundStatus("FAILED");
            audit.recordSystem("REFUND_FAILED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment),
                    gwName + " refund " + refund.id() + " failed");
            recordPaymentAudit(payment, null, "SYSTEM", "REFUND_FAILED",
                    EscrowStatus.REFUND_PENDING.dbValue(), EscrowStatus.REFUND_FAILED.dbValue(), payment.getRefundAmount(), refund.id());
            log.error("{} refund {} for payment {} FAILED - admin action required", gwName, refund.id(), paymentId);
        }
    }

    private void issueRefund(PaymentDO payment, String reason) {
        EscrowStatus status = payment.getEscrowStatus();
        if (!status.isRefundable()) {
            throw BusinessException.conflict(switch (status) {
                case DISBURSED -> "Payout was already released to the mentor; recover it from the mentor before refunding";
                case REFUND_PENDING -> "A refund is already in progress (" + payment.getRefundId() + ")";
                case REFUNDED -> "Payment was already refunded";
                default -> "Payment in state " + payment.getPaymentReceivingStatus() + " cannot be refunded";
            });
        }
        long now = System.currentTimeMillis();
        long amountPaise = Money.toPaise(payment.getPaymentAmount());
        payment.setRefundRequestedAt(now);
        payment.setRefundInitiatedAt(now);
        payment.setRefundReason(truncate(reason, 500));
        payment.setRefundAmount(payment.getPaymentAmount());
        String gwName = gatewayLabel(payment);
        AdminUserModel actor = safeActor();
        Long actorId = actor != null ? actor.getAdminId() : null;
        String actorRole = actor != null && actor.getRole() != null ? actor.getRole().name() : "ADMIN";

        if (amountPaise == 0) { // free session: nothing to send back
            markRefunded(payment);
            return;
        }
        String gatewayId = gatewayPaymentId(payment);
        if (gatewayId == null) {
            throw BusinessException.conflict("No " + gwName + " payment id recorded for this payment; refund it manually in the " + gwName + " dashboard");
        }
        GatewayPayment live = fetchLivePayment(payment, gatewayId);
        if (!live.isCaptured() && !"refunded".equalsIgnoreCase(live.status())) {
            throw BusinessException.conflict(gwName + " payment is in status '" + live.status() + "', it cannot be refunded");
        }
        if (live.amountRefundedPaise() >= live.amountPaise()) {
            // already refunded at the gateway (e.g. manually from the dashboard): just align our record
            markRefunded(payment);
            return;
        }
        long refundable = Math.min(amountPaise, live.amountPaise() - live.amountRefundedPaise());
        String receipt = (status == EscrowStatus.REFUND_FAILED && payment.getRefundId() != null)
                ? "adm-" + payment.getPaymentId() + "-r" + (now % 100_000L)
                : "adm-" + payment.getPaymentId();
        GatewayRefund refund = issueGatewayRefund(payment, gatewayId, refundable, receipt,
                Map.of("paymentId", String.valueOf(payment.getPaymentId()), "reason", truncate(reason, 250)));

        payment.setRefundId(refund.id());
        payment.setRefundAmount(Money.fromPaise(refund.amountPaise()));
        if (refund.isProcessed()) {
            markRefunded(payment);
        } else if (refund.isFailed()) {
            // keep the failed state (and refund id) so it shows up in the REFUND_FAILED queue for a retry
            payment.setEscrowStatus(EscrowStatus.REFUND_FAILED);
            payment.setRefundStatus("FAILED");
            recordPaymentAudit(payment, actorId, actorRole, "REFUND_FAILED",
                    status.dbValue(), EscrowStatus.REFUND_FAILED.dbValue(), payment.getRefundAmount(), reason);
            log.error("{} refund {} for payment {} failed immediately", gwName, refund.id(), payment.getPaymentId());
            return;
        } else {
            payment.setEscrowStatus(EscrowStatus.REFUND_PENDING);
            payment.setRefundStatus("INITIATED");
        }
        recordPaymentAudit(payment, actorId, actorRole, "REFUND_INITIATED",
                status.dbValue(), payment.getPaymentReceivingStatus(), payment.getRefundAmount(), reason);
        notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, payment.getPaymentId(),
                "A refund of ₹" + format(payment.getRefundAmount()) + " has been initiated to your original payment method.");
    }

    private void markRefunded(PaymentDO payment) {
        long now = System.currentTimeMillis();
        payment.setEscrowStatus(EscrowStatus.REFUNDED);
        payment.setPaymentStatus("REFUNDED");
        payment.setRefundStatus("PROCESSED");
        payment.setRefundedAt(now);
        payment.setRefundCompletedAt(now);
        if (payment.getDispute() == DisputeStatus.RAISED) {
            payment.setDispute(DisputeStatus.RESOLVED_REFUNDED);
        }
    }

    private AdminUserModel safeActor() {
        try {
            return currentAdmin != null ? currentAdmin.get() : null;
        } catch (Exception e) {
            return null;
        }
    }

    // =====================================================================================
    // COMMISSION
    // =====================================================================================

    @Override
    @Transactional(readOnly = true)
    public CommissionRateDTO getCommissionRate() {
        Optional<PlatformSettingDO> setting = platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY);
        return CommissionRateDTO.builder()
                .commissionPercentage(defaultCommissionPercentage())
                .description(setting.map(PlatformSettingDO::getDescription).orElse("Default platform commission"))
                .updatedAt(setting.map(PlatformSettingDO::getUpdatedAt).orElse(null))
                .updatedBy(setting.map(PlatformSettingDO::getUpdatedByEmail).orElse(null))
                .build();
    }

    @Override
    @Transactional
    public CommissionRateDTO updateCommissionRate(CommissionRateDTO request) {
        AdminUserModel admin = currentAdmin.get();
        double rate = Money.round(request.getCommissionPercentage());
        if (rate < 0 || rate > MAX_COMMISSION_PERCENTAGE) {
            throw BusinessException.badRequest("commissionPercentage must be between 0 and " + MAX_COMMISSION_PERCENTAGE);
        }
        double previous = defaultCommissionPercentage();
        PlatformSettingDO setting = platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY)
                .orElseGet(() -> PlatformSettingDO.builder().settingKey(COMMISSION_PERCENTAGE_KEY).build());
        setting.setSettingValue(String.valueOf(rate));
        setting.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim() : "Platform charge deducted from mentor session earnings");
        setting.setUpdatedAt(System.currentTimeMillis());
        setting.setUpdatedByEmail(admin.getEmailAddress());
        platformSettingDAO.save(setting);

        audit.record("COMMISSION_RATE_UPDATED", AuditTarget.PLATFORM_SETTING, COMMISSION_PERCENTAGE_KEY,
                Map.of("commissionPercentage", previous), Map.of("commissionPercentage", rate), setting.getDescription());
        return getCommissionRate();
    }

    @Override
    @Transactional(readOnly = true)
    public MentorCommissionDTO getMentorCommission(String mentorUserId) {
        return toMentorCommission(resolveUser(mentorUserId));
    }

    @Override
    @Transactional
    public MentorCommissionDTO updateMentorCommission(String mentorUserId, UpdateMentorCommissionRequestDTO request) {
        UserDO mentor = resolveUser(mentorUserId);
        Double newRate = request == null ? null : request.getCommissionPercentage();
        if (newRate != null) {
            if (newRate < 0 || newRate > MAX_COMMISSION_PERCENTAGE) {
                throw BusinessException.badRequest("commissionPercentage must be between 0 and " + MAX_COMMISSION_PERCENTAGE);
            }
            newRate = Money.round(newRate);
        }
        Double previous = mentor.getCustomCommissionPercentage();
        mentor.setCustomCommissionPercentage(newRate);
        userDAO.save(mentor);
        audit.record("MENTOR_COMMISSION_UPDATED", AuditTarget.USER, mentor.getUserId(),
                AdminAuditService.snapshot("customCommissionPercentage", previous),
                AdminAuditService.snapshot("customCommissionPercentage", newRate), null);
        return toMentorCommission(mentor);
    }

    @Override
    public double defaultCommissionPercentage() {
        return platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY)
                .map(s -> {
                    try {
                        return Double.parseDouble(s.getSettingValue());
                    } catch (NumberFormatException e) {
                        return DEFAULT_COMMISSION_PERCENTAGE;
                    }
                })
                .orElse(DEFAULT_COMMISSION_PERCENTAGE);
    }

    // =====================================================================================
    // POLICY SETTINGS, AUDIT LOGS, PAYOUT KYC & MENTOR WALLET DUES (v2.1.0)
    // =====================================================================================

    @Override
    @Transactional(readOnly = true)
    public PlatformSettingsDTO getPlatformSettings() {
        Optional<PlatformSettingDO> commissionRow = platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY);
        return PlatformSettingsDTO.builder()
                .commissionPercentage(defaultCommissionPercentage())
                .gatewayFeePercentage(getDoubleSetting(GATEWAY_FEE_PERCENTAGE_KEY, defaultGatewayFeePct))
                .escrowHoldHours(getIntSetting(ESCROW_HOLD_HOURS_KEY, defaultEscrowHoldHours))
                .cancelGraceMinutes(getIntSetting(CANCEL_GRACE_MINUTES_KEY, defaultCancelGraceMinutes))
                .maxReschedules(getIntSetting(MAX_RESCHEDULES_KEY, defaultMaxReschedules))
                .maxActiveUnpaidSessions(getIntSetting(MAX_ACTIVE_UNPAID_KEY, defaultMaxActiveUnpaid))
                .maxStrikes30Days(getIntSetting(MAX_STRIKES_30D_KEY, defaultMaxStrikes30d))
                .updatedAt(commissionRow.map(PlatformSettingDO::getUpdatedAt).orElse(null))
                .updatedBy(commissionRow.map(PlatformSettingDO::getUpdatedByEmail).orElse(null))
                .build();
    }

    @Override
    @Transactional
    public PlatformSettingsDTO updatePlatformSettings(PlatformSettingsDTO request) {
        AdminUserModel admin = currentAdmin.get();
        long now = System.currentTimeMillis();
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();

        if (request.getCommissionPercentage() != null) {
            double rate = Money.round(request.getCommissionPercentage());
            if (rate < 0 || rate > MAX_COMMISSION_PERCENTAGE) {
                throw BusinessException.badRequest("commissionPercentage must be between 0 and " + MAX_COMMISSION_PERCENTAGE);
            }
            before.put(COMMISSION_PERCENTAGE_KEY, defaultCommissionPercentage());
            upsertSetting(COMMISSION_PERCENTAGE_KEY, String.valueOf(rate), "Platform commission percentage deducted from mentor base earnings", now, admin.getEmailAddress());
            after.put(COMMISSION_PERCENTAGE_KEY, rate);
        }
        if (request.getGatewayFeePercentage() != null) {
            double gwFee = Money.round(request.getGatewayFeePercentage());
            if (gwFee < 0 || gwFee > MAX_GATEWAY_FEE_PERCENTAGE) {
                throw BusinessException.badRequest("gatewayFeePercentage must be between 0 and " + MAX_GATEWAY_FEE_PERCENTAGE);
            }
            before.put(GATEWAY_FEE_PERCENTAGE_KEY, getDoubleSetting(GATEWAY_FEE_PERCENTAGE_KEY, defaultGatewayFeePct));
            upsertSetting(GATEWAY_FEE_PERCENTAGE_KEY, String.valueOf(gwFee), "Learner checkout Option-A gross-up gateway charge percentage", now, admin.getEmailAddress());
            after.put(GATEWAY_FEE_PERCENTAGE_KEY, gwFee);
        }
        if (request.getEscrowHoldHours() != null) {
            int holdHours = request.getEscrowHoldHours();
            if (holdHours < 1 || holdHours > 720) {
                throw BusinessException.badRequest("escrowHoldHours must be between 1 and 720");
            }
            before.put(ESCROW_HOLD_HOURS_KEY, getIntSetting(ESCROW_HOLD_HOURS_KEY, defaultEscrowHoldHours));
            upsertSetting(ESCROW_HOLD_HOURS_KEY, String.valueOf(holdHours), "Hours after session completion before automated mentor payout", now, admin.getEmailAddress());
            after.put(ESCROW_HOLD_HOURS_KEY, holdHours);
        }
        if (request.getCancelGraceMinutes() != null) {
            int grace = request.getCancelGraceMinutes();
            if (grace < 0 || grace > 120) {
                throw BusinessException.badRequest("cancelGraceMinutes must be between 0 and 120");
            }
            before.put(CANCEL_GRACE_MINUTES_KEY, getIntSetting(CANCEL_GRACE_MINUTES_KEY, defaultCancelGraceMinutes));
            upsertSetting(CANCEL_GRACE_MINUTES_KEY, String.valueOf(grace), "Full base-amount refund grace window (minutes) after payment if >=2h before session", now, admin.getEmailAddress());
            after.put(CANCEL_GRACE_MINUTES_KEY, grace);
        }
        if (request.getMaxReschedules() != null) {
            int maxResched = request.getMaxReschedules();
            if (maxResched < 0 || maxResched > 10) {
                throw BusinessException.badRequest("maxReschedules must be between 0 and 10");
            }
            before.put(MAX_RESCHEDULES_KEY, getIntSetting(MAX_RESCHEDULES_KEY, defaultMaxReschedules));
            upsertSetting(MAX_RESCHEDULES_KEY, String.valueOf(maxResched), "Maximum accepted reschedules per session", now, admin.getEmailAddress());
            after.put(MAX_RESCHEDULES_KEY, maxResched);
        }
        if (request.getMaxActiveUnpaidSessions() != null) {
            int maxUnpaid = request.getMaxActiveUnpaidSessions();
            if (maxUnpaid < 1 || maxUnpaid > 20) {
                throw BusinessException.badRequest("maxActiveUnpaidSessions must be between 1 and 20");
            }
            before.put(MAX_ACTIVE_UNPAID_KEY, getIntSetting(MAX_ACTIVE_UNPAID_KEY, defaultMaxActiveUnpaid));
            upsertSetting(MAX_ACTIVE_UNPAID_KEY, String.valueOf(maxUnpaid), "Maximum concurrent unpaid bookings allowed per learner", now, admin.getEmailAddress());
            after.put(MAX_ACTIVE_UNPAID_KEY, maxUnpaid);
        }
        if (request.getMaxStrikes30Days() != null) {
            int maxStrikes = request.getMaxStrikes30Days();
            if (maxStrikes < 1 || maxStrikes > 20) {
                throw BusinessException.badRequest("maxStrikes30Days must be between 1 and 20");
            }
            before.put(MAX_STRIKES_30D_KEY, getIntSetting(MAX_STRIKES_30D_KEY, defaultMaxStrikes30d));
            upsertSetting(MAX_STRIKES_30D_KEY, String.valueOf(maxStrikes), "Rolling 30-day late cancellation strikes threshold for booking cooldown", now, admin.getEmailAddress());
            after.put(MAX_STRIKES_30D_KEY, maxStrikes);
        }
        if (after.isEmpty()) {
            throw BusinessException.badRequest("Provide at least one platform setting to update");
        }
        audit.record("PLATFORM_SETTINGS_UPDATED", AuditTarget.PLATFORM_SETTING, "ALL", before, after, "Policy updated by admin");
        return getPlatformSettings();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentAuditLogDTO> getPaymentAuditLogs(Long paymentId) {
        load(paymentId);
        if (paymentAuditLogDAO == null) {
            return List.of();
        }
        return paymentAuditLogDAO.findByPaymentIdOrderByCreatedAtAsc(paymentId).stream()
                .map(PaymentAuditLogDTO::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MentorPayoutAccountAdminDTO getMentorPayoutAccount(String mentorUserId) {
        UserDO mentor = resolveUser(mentorUserId);
        if (mentorPayoutAccountDAO == null) {
            throw BusinessException.notFound("Payout account repository is unavailable");
        }
        MentorPayoutAccountDO account = mentorPayoutAccountDAO
                .findFirstByUserAndIsPrimaryTrueOrderByCreatedAtDesc(mentor)
                .or(() -> mentorPayoutAccountDAO.findByUserOrderByCreatedAtDesc(mentor).stream().findFirst())
                .orElseThrow(() -> BusinessException.notFound("No payout account configured for mentor: " + mentor.getEmailAddress()));
        return MentorPayoutAccountAdminDTO.from(account);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MentorDueItemDTO> listMentorsWithPendingDues(int pageNo, int noOfRecords) {
        long now = System.currentTimeMillis();
        return userDAO.findByPendingDuesAmountGreaterThanOrderByPendingDuesAmountDesc(0.0, page(pageNo, noOfRecords, Sort.unsorted()))
                .map(u -> MentorDueItemDTO.from(u, now));
    }

    @Override
    @Transactional(readOnly = true)
    public MentorWalletSummaryDTO getMentorWalletSummary(String mentorUserId, int pageNo, int noOfRecords) {
        UserDO mentor = resolveUser(mentorUserId);
        long now = System.currentTimeMillis();
        String payoutStatus = mentorPayoutAccountDAO == null ? null :
                mentorPayoutAccountDAO.findFirstByUserAndIsPrimaryTrueOrderByCreatedAtDesc(mentor)
                        .map(MentorPayoutAccountDO::getVerificationStatus)
                        .orElse("NOT_CONFIGURED");
        List<MentorWalletSummaryDTO.LedgerItem> entries = mentorWalletLedgerDAO == null ? List.of() :
                mentorWalletLedgerDAO.findByMentorOrderByCreatedAtDesc(mentor, page(pageNo, noOfRecords, Sort.unsorted()))
                        .getContent().stream()
                        .map(MentorWalletSummaryDTO.LedgerItem::from)
                        .toList();
        return MentorWalletSummaryDTO.builder()
                .mentorUserId(HashIdUtil.encode(mentor.getUserId()))
                .mentorFullName(mentor.getFullName())
                .mentorEmail(mentor.getEmailAddress())
                .pendingDuesAmount(mentor.getPendingDuesAmount() != null ? Money.round(mentor.getPendingDuesAmount()) : 0.0)
                .bookingCooldownUntil(mentor.getBookingCooldownUntil())
                .cooldownActive(mentor.getBookingCooldownUntil() != null && mentor.getBookingCooldownUntil() > now)
                .payoutAccountVerificationStatus(payoutStatus)
                .ledgerEntries(entries)
                .build();
    }

    @Override
    @Transactional
    public MentorWalletSummaryDTO waiveMentorDues(String mentorUserId, WaiveDuesRequestDTO request) {
        UserDO mentor = resolveUser(mentorUserId);
        double currentDues = mentor.getPendingDuesAmount() == null ? 0.0 : Money.round(mentor.getPendingDuesAmount());
        if (currentDues <= 0.0) {
            throw BusinessException.conflict("Mentor has no pending dues to waive");
        }
        double waiveAmount = request.getAmount() == null
                ? currentDues
                : Math.min(currentDues, Money.round(request.getAmount()));
        if (waiveAmount <= 0.0) {
            throw BusinessException.badRequest("Waiver amount must be positive");
        }
        long now = System.currentTimeMillis();
        double newDues = Money.subtract(currentDues, waiveAmount);
        mentor.setPendingDuesAmount(newDues);
        userDAO.save(mentor);

        if (mentorWalletLedgerDAO != null) {
            mentorWalletLedgerDAO.save(MentorWalletLedgerDO.builder()
                    .mentor(mentor)
                    .entryType("ADMIN_WAIVER_CREDIT")
                    .signedAmount(waiveAmount)
                    .description(truncate("Admin waiver: " + request.getRemarks().trim(), 500))
                    .settled(true)
                    .createdAt(now)
                    .settledAt(now)
                    .build());
            if (newDues <= 0.0) {
                List<MentorWalletLedgerDO> unsettled = mentorWalletLedgerDAO.findByMentorAndSettledFalseOrderByCreatedAtAsc(mentor);
                for (MentorWalletLedgerDO entry : unsettled) {
                    entry.setSettled(true);
                    entry.setSettledAt(now);
                }
                if (!unsettled.isEmpty()) {
                    mentorWalletLedgerDAO.saveAll(unsettled);
                }
            }
        }

        audit.record("MENTOR_DUES_WAIVED", AuditTarget.MENTOR_WALLET, mentor.getUserId(),
                AdminAuditService.snapshot("pendingDuesAmount", currentDues),
                AdminAuditService.snapshot("pendingDuesAmount", newDues, "waivedAmount", waiveAmount),
                request.getRemarks().trim());
        notify(mentor, NotificationType.SYSTEM_ALERT, mentor.getUserId(),
                "₹" + format(waiveAmount) + " of your pending wallet dues were waived by Admin. Remaining dues: ₹" + format(newDues) + ".");
        return getMentorWalletSummary(mentorUserId, 1, 20);
    }

    // =====================================================================================
    // HELPERS
    // =====================================================================================

    /** Business rules (no network) that must hold before a payout can be released. */
    List<String> payoutBlockers(PaymentDO p, long now) {
        List<String> blockers = new ArrayList<>();
        EscrowStatus status = p.getEscrowStatus();
        if (!status.isPayoutEligible()) {
            blockers.add("payment must be in payout hold after a completed session (current: " + status + ")");
        }
        if (p.getDispute() == DisputeStatus.RAISED) {
            blockers.add("learner dispute is open");
        }
        if (reportUserDAO != null && p.getPaymentReceivedUserDO() != null
                && reportUserDAO.existsOpenReportAgainst(p.getPaymentReceivedUserDO(), UserReportSpecifications.OPEN_STATUSES)) {
            blockers.add("mentor has an open abuse/safety report");
        }
        if (!p.isCaptured()) {
            blockers.add("learner payment is not captured (status " + p.getPaymentStatus() + ")");
        }
        if (p.getExpectedPayoutDate() == null || p.getExpectedPayoutDate() > now) {
            blockers.add("post-session hold period has not ended"
                    + (p.getExpectedPayoutDate() != null ? " (ends " + new Date(p.getExpectedPayoutDate()) + ")" : ""));
        }
        if (status != EscrowStatus.CANCEL_COMPENSATION_PROCESSING && p.getRefundAmount() != null && p.getRefundAmount() > 0) {
            blockers.add("payment has a refund recorded");
        }
        if (netOf(p) <= 0) {
            blockers.add("net payout amount is zero");
        }
        return blockers;
    }

    private List<String> gatewayBlockers(PaymentDO p, GatewayPayment live) {
        List<String> blockers = new ArrayList<>();
        String gwName = gatewayLabel(p);
        if (!live.isCaptured()) {
            blockers.add(gwName + " reports the payment as '" + live.status() + "', not captured");
        }
        if (p.getEscrowStatus() == EscrowStatus.CANCEL_COMPENSATION_PROCESSING) {
            long remainingPaise = Math.max(0L, live.amountPaise() - live.amountRefundedPaise());
            long expectedNetPaise = Money.toPaise(netOf(p));
            if (remainingPaise < expectedNetPaise) {
                blockers.add(gwName + " remaining unrefunded balance ₹" + format(Money.fromPaise(remainingPaise))
                        + " is less than required mentor compensation ₹" + format(Money.fromPaise(expectedNetPaise)));
            }
        } else if (live.amountRefundedPaise() > 0) {
            blockers.add(gwName + " shows ₹" + format(Money.fromPaise(live.amountRefundedPaise())) + " already refunded");
        }
        long recorded = Money.toPaise(p.getPaymentAmount());
        if (live.amountPaise() != recorded) {
            blockers.add("amount mismatch: " + gwName + " ₹" + format(Money.fromPaise(live.amountPaise()))
                    + " vs recorded ₹" + format(p.getPaymentAmount()));
        }
        return blockers;
    }

    private String gatewayPaymentId(PaymentDO payment) {
        if (isCashfree(payment)) {
            // Cashfree payment ID when we have it; otherwise the order ID, from which Cashfree finds the payment.
            String txn = trim(payment.getTransactionId());
            if (txn != null) {
                return txn;
            }
            String sessionTxn = liveSessionDAO.findByPayment(payment)
                    .map(LiveSessionDO::getRazorpayPaymentId)
                    .map(PaymentAdminServiceImpl::trim)
                    .orElse(null);
            return sessionTxn != null ? sessionTxn : trim(payment.getOrderId());
        }
        // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
        // if (isPaytm(payment)) {
        //     String txn = trim(payment.getTransactionId());
        //     if (txn != null) {
        //         return txn;
        //     }
        //     String sessionTxn = liveSessionDAO.findByPayment(payment)
        //             .map(LiveSessionDO::getRazorpayPaymentId)
        //             .map(PaymentAdminServiceImpl::trim)
        //             .orElse(null);
        //     return sessionTxn != null ? sessionTxn : trim(payment.getOrderId());
        // }
        // if (payment.getTransactionId() != null && payment.getTransactionId().startsWith("pay_")) {
        //     return payment.getTransactionId();
        // }
        // return liveSessionDAO.findByPayment(payment)
        //         .map(LiveSessionDO::getRazorpayPaymentId)
        //         .filter(id -> id != null && id.startsWith("pay_"))
        //         .orElse(null);
        return trim(payment.getTransactionId());
    }

    // [Paytm disabled 18 Dec 2026: uncomment to restore]
    // private boolean isPaytm(PaymentDO p) {
    //     if (p == null) return false;
    //     if ("PAYTM".equalsIgnoreCase(p.getPaymentGateway())) return true;
    //     if (p.getOrderId() != null && (p.getOrderId().startsWith("JS_PTM_") || p.getOrderId().startsWith("ORDER_PAYTM_"))) return true;
    //     return p.getTransactionId() != null && p.getTransactionId().startsWith("TXN_PAYTM_");
    // }

    /** Cashfree rows are known only by the gateway column the user backend writes at checkout. */
    private static boolean isCashfree(PaymentDO p) {
        return p != null && CashfreeAdminGateway.NAME.equalsIgnoreCase(trim(p.getPaymentGateway()));
    }

    private String gatewayLabel(PaymentDO p) {
        if (isCashfree(p)) return "Cashfree";
        // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
        // return isPaytm(p) ? "Paytm" : "Razorpay";
        String name = p != null ? trim(p.getPaymentGateway()) : null;
        return name != null ? name : "Unknown gateway";
    }

    /** Only Cashfree is enabled: a payment taken by any other gateway cannot be checked or refunded here. */
    private BusinessException gatewayNotEnabled(PaymentDO payment) {
        return BusinessException.unavailable("The " + gatewayLabel(payment)
                + " gateway is not enabled on this server; only Cashfree payments can be checked or refunded");
    }

    private CashfreeAdminGateway requireCashfree() {
        if (cashfreeGateway == null || !cashfreeGateway.isConfigured()) {
            throw BusinessException.unavailable("Cashfree gateway is not configured on this server");
        }
        return cashfreeGateway;
    }

    private GatewayPayment fetchLivePayment(PaymentDO payment, String gatewayId) {
        if (isCashfree(payment)) {
            return requireCashfree().fetchPayment(payment.getOrderId(), gatewayId);
        }
        // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
        // if (isPaytm(payment)) {
        //     if (paytmGateway == null) {
        //         throw BusinessException.unavailable("Paytm gateway is not configured on this server");
        //     }
        //     return paytmGateway.fetchPayment(payment);
        // }
        // return gateway.fetchPayment(gatewayId);
        throw gatewayNotEnabled(payment);
    }

    private GatewayRefund issueGatewayRefund(PaymentDO payment, String gatewayId, long amountPaise, String receipt, Map<String, String> notes) {
        if (isCashfree(payment)) {
            String reason = notes != null ? notes.get("reason") : null;
            String note = "JobSifarish refund, payment " + payment.getPaymentId() + (reason != null && !reason.isBlank() ? ": " + reason : "");
            return requireCashfree().refund(payment.getOrderId(), amountPaise, receipt, note);
        }
        // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
        // if (isPaytm(payment)) {
        //     if (paytmGateway == null) {
        //         throw BusinessException.unavailable("Paytm gateway is not configured on this server");
        //     }
        //     return paytmGateway.refund(payment, amountPaise, receipt);
        // }
        // return gateway.refund(gatewayId, amountPaise, receipt, notes);
        throw gatewayNotEnabled(payment);
    }

    private GatewayRefund fetchGatewayRefund(PaymentDO payment, String gatewayId, String refundId) {
        if (isCashfree(payment)) {
            return requireCashfree().fetchRefund(payment.getOrderId(), refundId);
        }
        // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
        // if (isPaytm(payment)) {
        //     if (paytmGateway == null) {
        //         throw BusinessException.unavailable("Paytm gateway is not configured on this server");
        //     }
        //     return paytmGateway.fetchRefund(payment, refundId);
        // }
        // return gateway.fetchRefund(gatewayId, refundId);
        throw gatewayNotEnabled(payment);
    }

    private double effectiveBaseOf(PaymentDO p) {
        return (p.getSessionBaseAmount() != null && p.getSessionBaseAmount() > 0)
                ? p.getSessionBaseAmount()
                : p.getPaymentAmount();
    }

    private double commissionOf(PaymentDO p) {
        if (p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0) {
            return Money.round(p.getPlatformCommissionAmount());
        }
        Double pct = p.getPlatformCommissionPercentage() != null ? p.getPlatformCommissionPercentage() : DEFAULT_COMMISSION_PERCENTAGE;
        return Money.commission(effectiveBaseOf(p), pct);
    }

    private double netOf(PaymentDO p) {
        if (p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0) {
            return Money.round(p.getNetPayoutAmount());
        }
        return Money.subtract(effectiveBaseOf(p), commissionOf(p));
    }

    private void upsertSetting(String key, String value, String description, long now, String adminEmail) {
        PlatformSettingDO setting = platformSettingDAO.findBySettingKey(key)
                .orElseGet(() -> PlatformSettingDO.builder().settingKey(key).build());
        setting.setSettingValue(value);
        if (description != null && !description.isBlank()) {
            setting.setDescription(description);
        }
        setting.setUpdatedAt(now);
        setting.setUpdatedByEmail(adminEmail);
        platformSettingDAO.save(setting);
    }

    private double getDoubleSetting(String key, double fallback) {
        return platformSettingDAO.findBySettingKey(key)
                .map(s -> {
                    try {
                        return Double.parseDouble(s.getSettingValue().trim());
                    } catch (Exception e) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private int getIntSetting(String key, int fallback) {
        return platformSettingDAO.findBySettingKey(key)
                .map(s -> {
                    try {
                        return (int) Math.round(Double.parseDouble(s.getSettingValue().trim()));
                    } catch (Exception e) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private void recordPaymentAudit(PaymentDO payment, Long actorUserId, String actorRole, String eventType,
                                    String previousStatus, String newStatus, Double amount, String details) {
        if (paymentAuditLogDAO == null || payment == null) {
            return;
        }
        try {
            Long sessionId = null;
            if (payment.getReferenceId() != null) {
                sessionId = HashIdUtil.decodeOrParse(payment.getReferenceId());
            }
            paymentAuditLogDAO.save(PaymentAuditLogDO.builder()
                    .paymentId(payment.getPaymentId())
                    .sessionId(sessionId)
                    .orderId(payment.getOrderId())
                    .actorUserId(actorUserId)
                    .actorRole(actorRole)
                    .eventType(eventType)
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .amount(amount)
                    .details(truncate(details, 1000))
                    .createdAt(System.currentTimeMillis())
                    .build());
        } catch (Exception e) {
            log.debug("Failed to write PaymentAuditLogDO for payment {}: {}", payment.getPaymentId(), e.getMessage());
        }
    }

    private AdminPaymentItemDTO toItem(PaymentDO p) {
        return AdminPaymentItemDTO.from(p, commissionOf(p), netOf(p));
    }

    private Map<String, Object> snapshotOf(PaymentDO p) {
        return AdminAuditService.snapshot(
                "escrowStatus", p.getPaymentReceivingStatus(),
                "paymentStatus", p.getPaymentStatus(),
                "disputeStatus", p.getDisputeStatus(),
                "netPayoutAmount", p.getNetPayoutAmount(),
                "payoutReference", p.getPayoutTransactionId(),
                "refundId", p.getRefundId(),
                "refundAmount", p.getRefundAmount());
    }

    private Map<Long, String> sessionTopics(List<PaymentDO> payments) {
        Map<Long, String> topics = new HashMap<>();
        if (payments.isEmpty()) return topics;
        for (LiveSessionDO s : liveSessionDAO.findByPaymentIn(payments)) {
            if (s.getPayment() != null && s.getTopic() != null) {
                topics.put(s.getPayment().getPaymentId(), s.getTopic());
            }
        }
        return topics;
    }

    private PaymentDO load(Long paymentId) {
        return paymentDAO.findById(paymentId)
                .orElseThrow(() -> BusinessException.notFound("Payment not found: " + paymentId));
    }

    private PaymentDO lock(Long paymentId) {
        return paymentDAO.findByIdForUpdate(paymentId)
                .orElseThrow(() -> BusinessException.notFound("Payment not found: " + paymentId));
    }

    private UserDO resolveUser(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw BusinessException.badRequest("Mentor identifier is required");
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

    private MentorCommissionDTO toMentorCommission(UserDO mentor) {
        Double custom = mentor.getCustomCommissionPercentage();
        return MentorCommissionDTO.builder()
                .mentorUserId(HashIdUtil.encode(mentor.getUserId()))
                .mentorFullName(mentor.getFullName())
                .mentorEmail(mentor.getEmailAddress())
                .commissionPercentage(custom != null ? custom : defaultCommissionPercentage())
                .build();
    }

    private void notify(UserDO receiver, NotificationType type, Long typeId, String message) {
        if (receiver != null) {
            notifications.publish(null, receiver, type, typeId, message);
        }
    }

    private static EscrowStatus parseEscrowFilter(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) return null;
        try {
            EscrowStatus status = EscrowStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
            if (status != EscrowStatus.UNKNOWN) return status;
        } catch (IllegalArgumentException ignored) {
        }
        throw BusinessException.badRequest("Invalid escrowStatus '" + value + "'. Allowed: ALL, "
                + Arrays.stream(EscrowStatus.values()).filter(s -> s != EscrowStatus.UNKNOWN).map(Enum::name).toList());
    }

    private static DisputeStatus parseDisputeFilter(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) return null;
        try {
            return DisputeStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid disputeStatus '" + value + "'. Allowed: ALL, "
                    + Arrays.toString(DisputeStatus.values()));
        }
    }

    private static Pageable page(int pageNo, int noOfRecords, Sort sort) {
        return Paging.of(pageNo, noOfRecords, 20, sort);
    }

    private static PaymentMetricDTO metric(double amount, int count, String description) {
        return PaymentMetricDTO.builder().amount(Money.round(amount)).count(count).description(description).build();
    }

    private static String appendOutcome(String reason, String outcome) {
        return truncate((reason == null ? "" : reason + " -> ") + outcome, 1000);
    }

    private static String format(Double amount) {
        return String.format(Locale.ROOT, "%.2f", amount == null ? 0.0 : amount);
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
