package com.jobSifarish.specification;

import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.specification.criteria.SessionCriteria;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;

/** Query building for {@link LiveSessionDO}. */
public final class LiveSessionSpecifications {

    private LiveSessionSpecifications() {
    }

    public static Specification<LiveSessionDO> matching(SessionCriteria c) {
        return Specification.allOf(
                keyword(c.keyword()),
                status(c.status()),
                c.disputedOnly() ? disputed() : null);
    }

    /** Topic, mentor name/email or learner name/email contains the keyword. */
    public static Specification<LiveSessionDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> {
            Join<Object, Object> provider = root.join("provider", JoinType.LEFT);
            Join<Object, Object> learner = root.join("learner", JoinType.LEFT);
            return anyContainsIgnoreCase(cb, keyword,
                    root.get("topic"),
                    provider.get("fullName"), provider.get("emailAddress"),
                    learner.get("fullName"), learner.get("emailAddress"));
        };
    }

    public static Specification<LiveSessionDO> status(SessionStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("status"), status);
    }

    /** Sessions whose payment has an open dispute (same rule as the payment dispute queue). */
    public static Specification<LiveSessionDO> disputed() {
        return (root, q, cb) -> PaymentSpecifications.disputeRaised(cb, root.join("payment", JoinType.INNER));
    }
}
