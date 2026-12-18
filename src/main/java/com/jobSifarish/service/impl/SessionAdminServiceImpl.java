package com.jobSifarish.service.impl;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.service.SessionAdminService;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.specification.LiveSessionSpecifications;
import com.jobSifarish.specification.criteria.SessionCriteria;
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
 * Admin view and control of live mentorship sessions.
 *
 * <p>Admins may only move a session to CANCELLED (from any open state; a captured payment is refunded through
 * the payment gateway) or to COMPLETED (from CONFIRMED once it has started; this starts the escrow payout hold). Every
 * other change belongs to the mentor/learner flows in the user application. The "DISPUTED" filter is derived
 * from the payment's dispute state instead of writing a new session status the user application does not know.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionAdminServiceImpl implements SessionAdminService {

    private final LiveSessionDAO liveSessionDAO;
    private final PaymentAdminService paymentAdminService;
    private final AdminAuditService audit;
    private final NotificationEventPublisher notifications;

    @Override
    @Transactional(readOnly = true)
    public Page<PlatformSessionSummaryDTO> getSessions(String query, String status, int pageNo, int noOfRecords) {
        Pageable pageable = Paging.of(pageNo, noOfRecords, 10, Sort.by(Sort.Direction.DESC, "scheduledStartTime"));
        boolean disputedOnly = "DISPUTED".equalsIgnoreCase(status);
        SessionCriteria criteria = new SessionCriteria(query, disputedOnly ? null : parseStatusFilter(status), disputedOnly);
        return liveSessionDAO.findAll(LiveSessionSpecifications.matching(criteria), pageable).map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformSessionSummaryDTO getSessionDetail(String sessionId) {
        return toDTO(load(sessionId));
    }

    @Override
    @Transactional
    public PlatformSessionSummaryDTO updateSessionStatus(String sessionId, SessionStatusUpdateDTO request) {
        LiveSessionDO session = load(sessionId);
        SessionStatus target = SessionStatus.fromString(request.getStatus());
        SessionStatus current = session.getStatus();
        String remarks = request.getRemarks().trim();
        Map<String, Object> before = AdminAuditService.snapshot("status", current);

        if (target == SessionStatus.CANCELLED) {
            if (!OPEN_STATUSES.contains(current)) {
                throw BusinessException.conflict("Only open sessions can be cancelled (current status: " + current + ")");
            }
            assertPaymentAllowsCancellation(session);
            cancel(session, remarks);
            boolean refunded = paymentAdminService.refundForCancelledSession(session, "Session cancelled by admin: " + remarks);
            audit.record("SESSION_CANCELLED", AuditTarget.SESSION, session.getSessionId(), before,
                    AdminAuditService.snapshot("status", SessionStatus.CANCELLED, "refundIssued", refunded), remarks);
            notifyParticipants(session, NotificationType.SESSION_CANCELLED,
                    "Your session \"" + session.getTopic() + "\" was cancelled by the JobSifarish team. Reason: " + remarks
                            + (refunded ? " The learner's payment is being refunded." : ""));
        } else if (target == SessionStatus.COMPLETED) {
            if (current != SessionStatus.CONFIRMED) {
                throw BusinessException.conflict("Only CONFIRMED sessions can be marked completed (current status: " + current + ")");
            }
            if (session.getScheduledStartTime() != null && session.getScheduledStartTime() > System.currentTimeMillis()) {
                throw BusinessException.conflict("Session has not started yet; it cannot be marked completed");
            }
            if (session.getTotalAmount() != null && session.getTotalAmount() > 0
                    && (session.getPayment() == null || !session.getPayment().isCaptured())) {
                throw BusinessException.conflict("Session payment is not captured; it cannot be marked completed");
            }
            session.setStatus(SessionStatus.COMPLETED);
            session.setUpdatedAt(System.currentTimeMillis());
            paymentAdminService.startPayoutHold(session);
            audit.record("SESSION_COMPLETED", AuditTarget.SESSION, session.getSessionId(), before,
                    AdminAuditService.snapshot("status", SessionStatus.COMPLETED), remarks);
            notifyParticipants(session, NotificationType.SESSION_COMPLETED,
                    "Your session \"" + session.getTopic() + "\" was marked completed by the JobSifarish team.");
        } else {
            throw BusinessException.badRequest("Admins can only set a session to CANCELLED or COMPLETED");
        }
        return toDTO(session);
    }

    /**
     * Cancels every upcoming session of a suspended/deleted user or revoked mentor and refunds captured payments.
     * Refund problems (gateway down, payout already released) do not stop the account action: the session is
     * still cancelled and the issue is returned so the admin can handle that payment from the payments screen.
     */
    @Override
    @Transactional
    public CancellationSummary cancelUpcomingSessions(UserDO user, boolean onlyHostedByUser, String reason) {
        long now = System.currentTimeMillis();
        List<LiveSessionDO> sessions = onlyHostedByUser
                ? liveSessionDAO.findUpcomingHostedBy(user, OPEN_STATUSES, now)
                : liveSessionDAO.findUpcomingForUser(user, OPEN_STATUSES, now);

        int refunded = 0;
        List<String> refundIssues = new ArrayList<>();
        for (LiveSessionDO session : sessions) {
            cancel(session, reason);
            boolean refundIssued = false;
            try {
                assertPaymentAllowsCancellation(session);
                boolean wasCaptured = session.getPayment() != null
                        && (session.getPayment().isCaptured() || session.getPayment().getEscrowStatus() == EscrowStatus.REFUND_FAILED);
                refundIssued = paymentAdminService.refundForCancelledSession(session, reason);
                if (refundIssued) {
                    refunded++;
                } else if (wasCaptured) {
                    refundIssues.add("Session " + HashIdUtil.encode(session.getSessionId())
                            + ": Refund failed at payment gateway and requires manual retry");
                }
            } catch (BusinessException e) {
                refundIssues.add("Session " + HashIdUtil.encode(session.getSessionId()) + ": " + e.getMessage());
                log.warn("Refund for cancelled session {} needs manual action: {}", session.getSessionId(), e.getMessage());
            }
            audit.record("SESSION_CANCELLED", AuditTarget.SESSION, session.getSessionId(), null,
                    AdminAuditService.snapshot("status", SessionStatus.CANCELLED, "refundIssued", refundIssued), reason);
            notifyParticipants(session, NotificationType.SESSION_CANCELLED,
                    "Your session \"" + session.getTopic() + "\" was cancelled by the JobSifarish team."
                            + (refundIssued ? " The learner's payment is being refunded." : ""));
        }
        return new CancellationSummary(sessions.size(), refunded, refundIssues);
    }

    private void cancel(LiveSessionDO session, String reason) {
        long now = System.currentTimeMillis();
        session.setStatus(SessionStatus.CANCELLED);
        session.setCancellationReason(truncate("[Admin] " + reason, 500));
        session.setCancelledAt(now);
        session.setUpdatedAt(now);
    }

    private void assertPaymentAllowsCancellation(LiveSessionDO session) {
        PaymentDO payment = session.getPayment();
        if (payment != null && payment.getEscrowStatus() == EscrowStatus.DISBURSED) {
            throw BusinessException.conflict("The mentor payout for this session was already released; resolve it from the payments screen");
        }
    }

    private void notifyParticipants(LiveSessionDO session, NotificationType type, String message) {
        if (session.getProvider() != null) {
            notifications.publish(null, session.getProvider(), type, session.getSessionId(), message);
        }
        if (session.getLearner() != null) {
            notifications.publish(null, session.getLearner(), type, session.getSessionId(), message);
        }
    }

    private LiveSessionDO load(String sessionId) {
        Long id = HashIdUtil.decodeOrParse(sessionId);
        if (id == null) {
            throw BusinessException.badRequest("Invalid session id: " + sessionId);
        }
        return liveSessionDAO.findById(id).orElseThrow(() -> BusinessException.notFound("Session not found"));
    }

    private static SessionStatus parseStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        try {
            return SessionStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid status filter '" + status + "'. Allowed: ALL, DISPUTED, "
                    + Arrays.toString(SessionStatus.values()));
        }
    }

    private PlatformSessionSummaryDTO toDTO(LiveSessionDO s) {
        PaymentDO p = s.getPayment();
        DisputeStatus dispute = p != null ? p.getDispute() : DisputeStatus.NONE;
        return PlatformSessionSummaryDTO.builder()
                .sessionId(HashIdUtil.encode(s.getSessionId()))
                .topic(s.getTopic())
                .status(s.getStatus() != null ? s.getStatus().name() : null)
                .scheduledStartTime(s.getScheduledStartTime())
                .scheduledEndTime(s.getScheduledEndTime())
                .originalScheduledStartTime(s.getOriginalScheduledStartTime())
                .rescheduleCount(s.getRescheduleCount())
                .durationMinutes(s.getDurationMinutes())
                .meetingUrl(s.getMeetingUrl())
                .amount(p != null ? p.getPaymentAmount() : s.getTotalAmount())
                .sessionBaseAmount(p != null ? p.getSessionBaseAmount() : s.getTotalAmount())
                .learnerGatewayCharge(p != null ? p.getLearnerGatewayCharge() : null)
                .paymentGateway(p != null ? p.getPaymentGateway() : null)
                .paymentStatus(p != null ? p.getPaymentStatus() : null)
                .paymentId(p != null ? p.getPaymentId() : null)
                .escrowStatus(p != null ? p.getEscrowStatus().name() : null)
                .disputeStatus(dispute.name())
                .disputed(dispute == DisputeStatus.RAISED || (p != null && p.getEscrowStatus() == EscrowStatus.DISPUTED_ON_HOLD))
                .cancellationReason(s.getCancellationReason())
                .cancelledByUserId(s.getCancelledByUserId())
                .cancelledAt(s.getCancelledAt())
                .effectiveCancelPenaltyPct(s.getEffectiveCancelPenaltyPct())
                .mentorJoinedAt(s.getMentorJoinedAt())
                .learnerJoinedAt(s.getLearnerJoinedAt())
                .mentorUserId(s.getProvider() != null ? HashIdUtil.encode(s.getProvider().getUserId()) : null)
                .mentorName(s.getProvider() != null ? s.getProvider().getFullName() : null)
                .mentorEmail(s.getProvider() != null ? s.getProvider().getEmailAddress() : null)
                .learnerUserId(s.getLearner() != null ? HashIdUtil.encode(s.getLearner().getUserId()) : null)
                .learnerName(s.getLearner() != null ? s.getLearner().getFullName() : null)
                .learnerEmail(s.getLearner() != null ? s.getLearner().getEmailAddress() : null)
                .ratingValue(s.getRatingValue())
                .reviewComment(s.getReviewComment())
                .build();
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
