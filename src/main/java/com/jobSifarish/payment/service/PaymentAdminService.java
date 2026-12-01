package com.jobSifarish.payment.service;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dao.PlatformSettingDAO;
import com.jobSifarish.payment.dao.projection.PaymentStatusTotals;
import com.jobSifarish.payment.dao.projection.RefundTotals;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PlatformSettingDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.gateway.PaymentGateway;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dao.projection.CountAndAmount;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.specification.PaymentSpecifications;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
 *   <li>refunds are executed through Razorpay and only marked REFUNDED when the gateway confirms;</li>
 *   <li>payouts are never automatic: an admin verifies the payment at the gateway and records the real
 *       bank/UPI transfer reference, which must be unique;</li>
 *   <li>every change writes an audit entry in the same transaction.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentAdminService {

    public static final String COMMISSION_PERCENTAGE_KEY = "COMMISSION_PERCENTAGE";
    public static final double DEFAULT_COMMISSION_PERCENTAGE = 10.0;
    public static final double MAX_COMMISSION_PERCENTAGE = 50.0;

    private final PaymentDAO paymentDAO;
    private final PlatformSettingDAO platformSettingDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final UserDAO userDAO;
    private final PaymentGateway gateway;
    private final AdminAuditService audit;
    private final CurrentAdmin currentAdmin;
    private final NotificationEventPublisher notifications;

    @org.springframework.beans.factory.annotation.Value("${app.payment.escrow-hold-days:3}")
    private long escrowHoldDays = 3;

    // =====================================================================================
    // READ: transactions, overview, queues
    // =====================================================================================

    @Transactional(readOnly = true)
    public Page<AdminPaymentItemDTO> listTransactions(String escrowStatus, String disputeStatus,
                                                      String query, int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.by(Sort.Direction.DESC, "paymentTime"));
        PaymentCriteria criteria = new PaymentCriteria(parseEscrowFilter(escrowStatus), parseDisputeFilter(disputeStatus), query);
        return paymentDAO.findAll(PaymentSpecifications.matching(criteria), pageable).map(this::toItem);
    }

    @Transactional(readOnly = true)
    public AdminPaymentItemDTO getTransaction(Long paymentId) {
        return toItem(load(paymentId));
    }

    @Transactional(readOnly = true)
    public AdminPaymentOverviewDTO overview() {
        double inEscrow = 0, processing = 0, disbursedNet = 0, disputed = 0, refundPending = 0, refundFailed = 0;
        int inEscrowCount = 0, processingCount = 0, disbursedCount = 0, disputedCount = 0, refundPendingCount = 0, refundFailedCount = 0;
        double grossVolume = 0, commissionEarned = 0, commissionPending = 0;

        for (PaymentStatusTotals row : paymentDAO.aggregateByStatus()) {
            EscrowStatus status = EscrowStatus.fromDb(row.getReceivingStatus());
            String paymentStatus = row.getPaymentStatus();
            int count = row.getTotal().intValue();
            double gross = row.getGross().doubleValue();
            double commission = row.getCommission().doubleValue();
            double net = row.getNet().doubleValue();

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
                    switch (status) {
                        case HELD_IN_ESCROW -> { inEscrow += gross; inEscrowCount += count; commissionPending += commission; }
                        case PAYOUT_HOLD -> { processing += net; processingCount += count; commissionPending += commission; }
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

        return AdminPaymentOverviewDTO.builder()
                .paymentReceived(metric(received, inEscrowCount + processingCount + disputedCount,
                        "Captured learner payments currently held by the platform (escrow, payout hold, disputed)"))
                .paymentProcessed(metric(processing, processingCount,
                        "Net mentor payouts of completed sessions in the post-session hold / awaiting admin release"))
                .paymentCompleted(metric(disbursedNet, disbursedCount, "Net mentor payouts released with a verified transfer reference"))
                .paymentPending(metric(pendingAmount, pendingCount, "Bookings awaiting learner payment"))
                .paymentDisputed(metric(disputed, disputedCount, "Payments frozen by a learner dispute"))
                .refundPending(metric(refundPending, refundPendingCount, "Refunds requested at Razorpay, awaiting confirmation"))
                .refunded(metric(refunded, refundedCount, "Refunds confirmed by Razorpay"))
                .refundFailed(metric(refundFailed, refundFailedCount, "Refunds rejected by Razorpay; retry or handle manually"))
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
                .currency("INR")
                .build();
    }

    @Transactional(readOnly = true)
    public Page<AdminPaymentItemDTO> listEligiblePayouts(int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.unsorted());
        return paymentDAO.findEligiblePayouts(System.currentTimeMillis(), PaymentDO.CAPTURED_STATUSES, pageable)
                .map(this::toItem);
    }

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
    @Transactional(readOnly = true)
    public GatewayVerificationDTO verifyForPayout(Long paymentId) {
        PaymentDO payment = load(paymentId);
        List<String> blockers = payoutBlockers(payment, System.currentTimeMillis());
        String gatewayId = gatewayPaymentId(payment);
        GatewayPayment live = null;
        if (gatewayId == null) {
            blockers.add("No Razorpay payment id recorded for this payment");
        } else {
            live = gateway.fetchPayment(gatewayId);
            blockers.addAll(gatewayBlockers(payment, live));
        }
        return GatewayVerificationDTO.builder()
                .paymentId(paymentId)
                .gatewayPaymentId(gatewayId)
                .gatewayStatus(live != null ? live.status() : null)
                .gatewayAmount(live != null ? Money.fromPaise(live.amountPaise()) : null)
                .gatewayAmountRefunded(live != null ? Money.fromPaise(live.amountRefundedPaise()) : null)
                .recordedAmount(payment.getPaymentAmount())
                .amountMatches(live != null && live.amountPaise() == Money.toPaise(payment.getPaymentAmount()))
                .eligibleForPayout(blockers.isEmpty())
                .blockers(blockers)
                .build();
    }

    /**
     * Records a mentor payout the admin has actually transferred. Re-verifies everything under a row lock,
     * including the live Razorpay payment, so a payment that was refunded/charged back cannot be paid out.
     */
    @Transactional
    public AdminPaymentItemDTO disbursePayout(Long paymentId, PayoutDisbursementRequestDTO request) {
        UserDO admin = currentAdmin.get();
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
            throw BusinessException.conflict("Payout cannot be released: no Razorpay payment id recorded for this payment");
        }
        List<String> gatewayIssues = gatewayBlockers(payment, gateway.fetchPayment(gatewayId));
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

        audit.record("PAYOUT_DISBURSED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), request.getRemarks());
        notify(payment.getPaymentReceivedUserDO(), NotificationType.PAYMENT_DISBURSED, paymentId,
                "Your payout of ₹" + format(net) + " has been transferred (reference " + reference + ").");
        return toItem(payment);
    }

    // =====================================================================================
    // DISPUTES + REFUNDS
    // =====================================================================================

    @Transactional
    public AdminPaymentItemDTO resolveDispute(Long paymentId, DisputeResolutionRequestDTO request) {
        PaymentDO payment = lock(paymentId);
        if (payment.getDispute() != DisputeStatus.RAISED && payment.getEscrowStatus() != EscrowStatus.DISPUTED_ON_HOLD) {
            throw BusinessException.conflict("Payment has no open dispute (dispute status: " + payment.getDispute() + ")");
        }
        Map<String, Object> before = snapshotOf(payment);
        String notes = request.getAdminNotes().trim();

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
            notify(payment.getPaymentReceivedUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "The dispute on your session was resolved in your favour. The payout will be released after admin verification.");
            notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "Your dispute was reviewed and not upheld. Reason: " + notes);
        } else {
            issueRefund(payment, notes);
            payment.setDispute(DisputeStatus.RESOLVED_REFUNDED);
            payment.setDisputeReason(appendOutcome(payment.getDisputeReason(), "REFUNDED TO LEARNER"));
            audit.record("DISPUTE_REFUNDED_TO_LEARNER", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), notes);
            notify(payment.getPaymentReceivedUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "The learner's dispute was upheld and the session payment was refunded. Reason: " + notes);
        }
        return toItem(payment);
    }

    /** Admin-initiated full refund (goodwill, duplicate charge, mentor no-show...). */
    @Transactional
    public AdminPaymentItemDTO refundPayment(Long paymentId, RefundRequestDTO request) {
        PaymentDO payment = lock(paymentId);
        Map<String, Object> before = snapshotOf(payment);
        issueRefund(payment, request.getReason().trim());
        audit.record("PAYMENT_REFUNDED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment), request.getReason());
        return toItem(payment);
    }

    /**
     * Moves the payment of a session the admin marked COMPLETED into the post-session payout hold.
     * Deliberately not {@code @Transactional}: it always runs inside the caller's transaction.
     */
    public void startPayoutHold(LiveSessionDO session) {
        if (session.getPayment() == null) {
            return;
        }
        PaymentDO payment = lock(session.getPayment().getPaymentId());
        if (payment.getEscrowStatus() != EscrowStatus.HELD_IN_ESCROW || !payment.isCaptured()) {
            return;
        }
        Map<String, Object> before = snapshotOf(payment);
        payment.setEscrowStatus(EscrowStatus.PAYOUT_HOLD);
        payment.setExpectedPayoutDate(System.currentTimeMillis() + escrowHoldDays * 24L * 60L * 60L * 1000L);
        payment.setPlatformCommissionAmount(commissionOf(payment));
        payment.setNetPayoutAmount(netOf(payment));
        audit.record("PAYOUT_HOLD_STARTED", AuditTarget.PAYMENT, payment.getPaymentId(), before, snapshotOf(payment),
                "Session " + session.getSessionId() + " marked completed by admin");
    }

    /**
     * Refund used when an admin cancels a paid session or suspends an account. Returns false when there is
     * nothing to refund (no captured payment). Deliberately not {@code @Transactional}: it runs inside the
     * caller's transaction, and a gateway error here must not mark that whole transaction rollback-only.
     */
    public boolean refundForCancelledSession(LiveSessionDO session, String reason) {
        if (session.getPayment() == null) {
            return false;
        }
        PaymentDO payment = lock(session.getPayment().getPaymentId());
        if (!payment.isCaptured() && payment.getEscrowStatus() != EscrowStatus.REFUND_FAILED) {
            return false;
        }
        Map<String, Object> before = snapshotOf(payment);
        issueRefund(payment, reason);
        audit.record("PAYMENT_REFUNDED_SESSION_CANCELLED", AuditTarget.PAYMENT, payment.getPaymentId(),
                before, snapshotOf(payment), reason);
        return true;
    }

    /** Called by the reconciliation scheduler for each REFUND_PENDING payment. */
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
        GatewayRefund refund = gateway.fetchRefund(gatewayId, payment.getRefundId());
        Map<String, Object> before = snapshotOf(payment);
        if (refund.isProcessed()) {
            markRefunded(payment);
            audit.recordSystem("REFUND_CONFIRMED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment),
                    "Razorpay refund " + refund.id() + " processed");
            notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, paymentId,
                    "Your refund of ₹" + format(payment.getRefundAmount()) + " has been processed to your original payment method.");
        } else if (refund.isFailed()) {
            payment.setEscrowStatus(EscrowStatus.REFUND_FAILED);
            audit.recordSystem("REFUND_FAILED", AuditTarget.PAYMENT, paymentId, before, snapshotOf(payment),
                    "Razorpay refund " + refund.id() + " failed");
            log.error("Razorpay refund {} for payment {} FAILED - admin action required", refund.id(), paymentId);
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
        payment.setRefundAmount(payment.getPaymentAmount());

        if (amountPaise == 0) { // free session: nothing to send back
            markRefunded(payment);
            return;
        }
        String gatewayId = gatewayPaymentId(payment);
        if (gatewayId == null) {
            throw BusinessException.conflict("No Razorpay payment id recorded for this payment; refund it manually in the Razorpay dashboard");
        }
        GatewayPayment live = gateway.fetchPayment(gatewayId);
        if (!live.isCaptured() && !"refunded".equalsIgnoreCase(live.status())) {
            throw BusinessException.conflict("Razorpay payment is in status '" + live.status() + "', it cannot be refunded");
        }
        if (live.amountRefundedPaise() >= live.amountPaise()) {
            // already refunded at the gateway (e.g. manually from the dashboard): just align our record
            markRefunded(payment);
            return;
        }
        long refundable = Math.min(amountPaise, live.amountPaise() - live.amountRefundedPaise());
        GatewayRefund refund = gateway.refund(gatewayId, refundable, "adm-" + payment.getPaymentId(),
                Map.of("paymentId", String.valueOf(payment.getPaymentId()), "reason", truncate(reason, 250)));

        payment.setRefundId(refund.id());
        payment.setRefundAmount(Money.fromPaise(refund.amountPaise()));
        if (refund.isProcessed()) {
            markRefunded(payment);
        } else if (refund.isFailed()) {
            // keep the failed state (and refund id) so it shows up in the REFUND_FAILED queue for a retry
            payment.setEscrowStatus(EscrowStatus.REFUND_FAILED);
            log.error("Razorpay refund {} for payment {} failed immediately", refund.id(), payment.getPaymentId());
            return;
        } else {
            payment.setEscrowStatus(EscrowStatus.REFUND_PENDING);
        }
        notify(payment.getPaymentByUserDO(), NotificationType.DISPUTE_RESOLVED, payment.getPaymentId(),
                "A refund of ₹" + format(payment.getRefundAmount()) + " has been initiated to your original payment method.");
    }

    private void markRefunded(PaymentDO payment) {
        payment.setEscrowStatus(EscrowStatus.REFUNDED);
        payment.setPaymentStatus("REFUNDED");
        payment.setRefundedAt(System.currentTimeMillis());
    }

    // =====================================================================================
    // COMMISSION
    // =====================================================================================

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

    @Transactional
    public CommissionRateDTO updateCommissionRate(CommissionRateDTO request) {
        UserDO admin = currentAdmin.get();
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

    @Transactional(readOnly = true)
    public MentorCommissionDTO getMentorCommission(String mentorUserId) {
        return toMentorCommission(resolveUser(mentorUserId));
    }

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
    // HELPERS
    // =====================================================================================

    /** Business rules (no network) that must hold before a payout can be released. */
    List<String> payoutBlockers(PaymentDO p, long now) {
        List<String> blockers = new ArrayList<>();
        EscrowStatus status = p.getEscrowStatus();
        if (status != EscrowStatus.PAYOUT_HOLD) {
            blockers.add("payment must be in payout hold after a completed session (current: " + status + ")");
        }
        if (p.getDispute() == DisputeStatus.RAISED) {
            blockers.add("learner dispute is open");
        }
        if (!p.isCaptured()) {
            blockers.add("learner payment is not captured (status " + p.getPaymentStatus() + ")");
        }
        if (p.getExpectedPayoutDate() == null || p.getExpectedPayoutDate() > now) {
            blockers.add("post-session hold period has not ended"
                    + (p.getExpectedPayoutDate() != null ? " (ends " + new Date(p.getExpectedPayoutDate()) + ")" : ""));
        }
        if (p.getRefundAmount() != null && p.getRefundAmount() > 0) {
            blockers.add("payment has a refund recorded");
        }
        if (netOf(p) <= 0) {
            blockers.add("net payout amount is zero");
        }
        return blockers;
    }

    private List<String> gatewayBlockers(PaymentDO p, GatewayPayment live) {
        List<String> blockers = new ArrayList<>();
        if (!live.isCaptured()) {
            blockers.add("Razorpay reports the payment as '" + live.status() + "', not captured");
        }
        if (live.amountRefundedPaise() > 0) {
            blockers.add("Razorpay shows ₹" + format(Money.fromPaise(live.amountRefundedPaise())) + " already refunded");
        }
        long recorded = Money.toPaise(p.getPaymentAmount());
        if (live.amountPaise() != recorded) {
            blockers.add("amount mismatch: Razorpay ₹" + format(Money.fromPaise(live.amountPaise()))
                    + " vs recorded ₹" + format(p.getPaymentAmount()));
        }
        return blockers;
    }

    private String gatewayPaymentId(PaymentDO payment) {
        if (payment.getTransactionId() != null && payment.getTransactionId().startsWith("pay_")) {
            return payment.getTransactionId();
        }
        return liveSessionDAO.findByPayment(payment)
                .map(LiveSessionDO::getRazorpayPaymentId)
                .filter(id -> id != null && id.startsWith("pay_"))
                .orElse(null);
    }

    private double commissionOf(PaymentDO p) {
        if (p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0) {
            return Money.round(p.getPlatformCommissionAmount());
        }
        Double pct = p.getPlatformCommissionPercentage() != null ? p.getPlatformCommissionPercentage() : DEFAULT_COMMISSION_PERCENTAGE;
        return Money.commission(p.getPaymentAmount(), pct);
    }

    private double netOf(PaymentDO p) {
        if (p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0) {
            return Money.round(p.getNetPayoutAmount());
        }
        return Money.subtract(p.getPaymentAmount(), commissionOf(p));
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
