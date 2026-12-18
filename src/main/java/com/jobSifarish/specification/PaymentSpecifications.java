package com.jobSifarish.specification;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.report.PaymentFigures;
import com.jobSifarish.payment.report.PaymentOutcome;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Set;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;

/** Query building for {@link PaymentDO}. */
public final class PaymentSpecifications {

    /** Stored escrow values (current and older spellings) for money still with the platform. */
    private static final List<String> WAITING_STATUSES = List.of(
            EscrowStatus.HELD_IN_ESCROW.dbValue(), EscrowStatus.PAYOUT_HOLD.dbValue(),
            EscrowStatus.CANCEL_COMPENSATION_PROCESSING.dbValue(), EscrowStatus.PAYOUT_INITIATED.dbValue(),
            EscrowStatus.PAYOUT_FAILED.dbValue(), EscrowStatus.PAYOUT_REVERSED.dbValue(),
            EscrowStatus.DISPUTED_ON_HOLD.dbValue(), EscrowStatus.REFUND_PENDING.dbValue(),
            EscrowStatus.REFUND_FAILED.dbValue(), "PROCESSING", "PAYOUT_HOLD", "REFUND_INITIATED", "");

    private PaymentSpecifications() {
    }

    public static Specification<PaymentDO> matching(PaymentCriteria c) {
        return Specification.allOf(
                escrowStatus(c.escrowStatus()),
                disputeStatus(c.disputeStatus()),
                keyword(c.keyword()),
                paidBetween(c.paidFrom(), c.paidTo()),
                mentor(c.mentorUserId()),
                learner(c.learnerUserId()),
                gateway(c.gateway()),
                outcomes(c.outcomes()));
    }

    public static Specification<PaymentDO> escrowStatus(EscrowStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("paymentReceivingStatus"), status.dbValue());
    }

    public static Specification<PaymentDO> disputeStatus(DisputeStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("disputeStatus"), status.name());
    }

    /** Paid between two moments (epoch millis, both inclusive); either end may be open. */
    public static Specification<PaymentDO> paidBetween(Long from, Long to) {
        if (from == null && to == null) return null;
        return (root, q, cb) -> {
            Path<Long> time = root.get("paymentTime");
            if (from == null) return cb.lessThanOrEqualTo(time, to);
            if (to == null) return cb.greaterThanOrEqualTo(time, from);
            return cb.between(time, from, to);
        };
    }

    /** Payout released between two moments (epoch millis, both inclusive). */
    public static Specification<PaymentDO> disbursedBetween(long from, long to) {
        return (root, q, cb) -> cb.between(root.get("disbursedAt"), from, to);
    }

    /**
     * Something happened to the payment in the range: paid, refund started or completed, or payout released.
     * Reports load these rows and count each event on its own day.
     */
    public static Specification<PaymentDO> touchedBetween(long from, long to) {
        return (root, q, cb) -> cb.or(
                cb.between(root.get("paymentTime"), from, to),
                cb.between(root.get("disbursedAt"), from, to),
                cb.between(root.get("refundCompletedAt"), from, to),
                cb.between(root.get("refundedAt"), from, to),
                cb.between(root.get("refundInitiatedAt"), from, to));
    }

    /** Money still with the platform right now: escrow, payout hold, dispute, refund in progress. */
    public static Specification<PaymentDO> moneyWaiting() {
        return (root, q, cb) -> cb.or(
                cb.isNull(root.get("paymentReceivingStatus")),
                root.get("paymentReceivingStatus").in(WAITING_STATUSES));
    }

    /** At least one of the outcomes; the same rules as {@link PaymentOutcome#of(PaymentDO)}. Empty means any. */
    public static Specification<PaymentDO> outcomes(Set<PaymentOutcome> wanted) {
        if (wanted == null || wanted.isEmpty()) return null;
        return (root, q, cb) -> cb.or(wanted.stream().map(o -> outcome(o, root, cb)).toArray(Predicate[]::new));
    }

    private static Predicate outcome(PaymentOutcome o, Root<PaymentDO> root, CriteriaBuilder cb) {
        Path<String> paymentStatus = root.get("paymentStatus");
        Expression<String> pay = cb.upper(cb.trim(paymentStatus));
        Predicate paid = cb.and(cb.isNotNull(paymentStatus), pay.in(PaymentFigures.PAID_STATUSES), cb.isNotNull(root.get("paymentTime")));
        Expression<String> escrow = cb.upper(cb.trim(cb.coalesce(root.<String>get("paymentReceivingStatus"), "")));
        Expression<String> role = cb.upper(cb.trim(cb.coalesce(root.<String>get("cancelledByRole"), "")));
        Expression<String> dispute = cb.upper(cb.trim(cb.coalesce(root.<String>get("disputeStatus"), "")));
        Predicate refundDone = cb.and(
                cb.or(cb.isNotNull(root.get("refundCompletedAt")), cb.isNotNull(root.get("refundedAt"))),
                cb.gt(cb.coalesce(root.<Double>get("refundAmount"), root.<Double>get("paymentAmount")), 0));
        return switch (o) {
            case UNPAID -> cb.or(cb.isNull(paymentStatus), cb.isNull(root.get("paymentTime")), cb.not(pay.in(PaymentFigures.PAID_STATUSES)));
            case PAID_OUT -> cb.and(paid, escrow.in(PaymentOutcome.PAID_OUT_STATUSES));
            case AWAITING_PAYOUT -> cb.and(paid, escrow.in(PaymentOutcome.AWAITING_STATUSES));
            case UPCOMING -> cb.and(paid, cb.or(cb.equal(escrow, ""), cb.equal(escrow, EscrowStatus.HELD_IN_ESCROW.dbValue())),
                    cb.equal(role, ""));
            case CANCELLED_BY_LEARNER -> cb.and(paid, cb.equal(role, "LEARNER"));
            case CANCELLED_BY_MENTOR -> cb.and(paid, cb.equal(role, "MENTOR"));
            case REFUNDED -> cb.and(paid, refundDone);
            case REFUND_IN_PROGRESS -> cb.and(paid, cb.or(escrow.in(PaymentOutcome.REFUND_WAITING_STATUSES),
                    cb.and(cb.not(refundDone), cb.equal(pay, "REFUND_INITIATED"))));
            case DISPUTED -> cb.and(paid, cb.or(cb.equal(dispute, DisputeStatus.RAISED.name()),
                    cb.equal(escrow, EscrowStatus.DISPUTED_ON_HOLD.dbValue())));
        };
    }

    public static Specification<PaymentDO> mentor(Long mentorUserId) {
        return mentorUserId == null ? null
                : (root, q, cb) -> cb.equal(root.get("paymentReceivedUserDO").get("userId"), mentorUserId);
    }

    public static Specification<PaymentDO> learner(Long learnerUserId) {
        return learnerUserId == null ? null
                : (root, q, cb) -> cb.equal(root.get("paymentByUserDO").get("userId"), learnerUserId);
    }

    /** Gateway name, upper-cased by the caller (e.g. CASHFREE). */
    public static Specification<PaymentDO> gateway(String upperCaseGateway) {
        return upperCaseGateway == null ? null
                : (root, q, cb) -> cb.equal(cb.upper(root.get("paymentGateway")), upperCaseGateway);
    }

    /** Order id, gateway transaction id, learner email or mentor email contains the keyword. */
    public static Specification<PaymentDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> {
            Join<Object, Object> learner = root.join("paymentByUserDO", JoinType.LEFT);
            Join<Object, Object> mentor = root.join("paymentReceivedUserDO", JoinType.LEFT);
            return anyContainsIgnoreCase(cb, keyword,
                    root.get("orderId"), root.get("transactionId"),
                    learner.get("emailAddress"), mentor.get("emailAddress"));
        };
    }

    /**
     * Payments in the dispute queue: {@code open = true} raised and unresolved, {@code false} resolved,
     * {@code null} both.
     */
    public static Specification<PaymentDO> dispute(Boolean open) {
        return (root, q, cb) -> {
            Predicate raised = disputeRaised(cb, root);
            Predicate closed = root.get("disputeStatus").in(DisputeStatus.RESOLVED.name(), DisputeStatus.RESOLVED_REFUNDED.name());
            if (open == null) return cb.or(raised, closed);
            return open ? raised : cb.and(closed, cb.not(raised));
        };
    }

    /**
     * "This payment has an open dispute", for any path that points at a payment. Session queries reach the
     * payment through a join and reuse this, so the session screen and the dispute queue agree.
     */
    public static Predicate disputeRaised(CriteriaBuilder cb, From<?, ?> payment) {
        return cb.or(
                cb.equal(payment.get("disputeStatus"), DisputeStatus.RAISED.name()),
                cb.equal(payment.get("paymentReceivingStatus"), EscrowStatus.DISPUTED_ON_HOLD.dbValue()));
    }
}
