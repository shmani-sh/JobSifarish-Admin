package com.jobSifarish.specification;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;

/** Query building for {@link PaymentDO}. */
public final class PaymentSpecifications {

    private PaymentSpecifications() {
    }

    public static Specification<PaymentDO> matching(PaymentCriteria c) {
        return Specification.allOf(
                escrowStatus(c.escrowStatus()),
                disputeStatus(c.disputeStatus()),
                keyword(c.keyword()));
    }

    public static Specification<PaymentDO> escrowStatus(EscrowStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("paymentReceivingStatus"), status.dbValue());
    }

    public static Specification<PaymentDO> disputeStatus(DisputeStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("disputeStatus"), status.name());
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
