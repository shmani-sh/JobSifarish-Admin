package com.jobSifarish.specification;

import com.jobSifarish.analytics.UserFilter;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.report.PaymentFigures;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.specification.criteria.UserCriteria;
import com.jobSifarish.specification.criteria.UserCriteria.AccountState;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;

/** Query building for {@link UserDO}. */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<UserDO> matching(UserCriteria c) {
        return Specification.allOf(
                role(c.role()),
                keyword(c.keyword()),
                accountState(c.state()),
                mentorVerified(c.mentorVerified()),
                emailVerified(c.emailVerified()));
    }

    /** A given role, or, when none is asked for, every platform user except administrators. */
    public static Specification<UserDO> role(Role role) {
        return (root, q, cb) -> role != null
                ? cb.equal(root.get("userRole"), role)
                : cb.notEqual(root.get("userRole"), Role.ADMIN);
    }

    /** Name, email, phone, headline or location contains the keyword. */
    public static Specification<UserDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> anyContainsIgnoreCase(cb, keyword,
                root.get("fullName"), root.get("emailAddress"), root.get("mobileNumber"),
                root.get("jobProfileName"), root.get("city"), root.get("state"), root.get("country"));
    }

    public static Specification<UserDO> accountState(AccountState state) {
        return switch (state == null ? AccountState.ALL : state) {
            case ALL -> null;
            case BLOCKED -> (root, q, cb) -> cb.isTrue(root.get("isUserBlocked"));
            case DELETED -> (root, q, cb) -> cb.isTrue(root.get("isDeleted"));
            case ACTIVE -> (root, q, cb) -> cb.and(cb.isFalse(root.get("isUserBlocked")), cb.isFalse(root.get("isDeleted")));
            case REPORTED -> (root, q, cb) -> {
                Subquery<Long> reported = q.subquery(Long.class);
                Root<ReportUserDO> report = reported.from(ReportUserDO.class);
                reported.select(report.get("reportedToUserDO").get("userId"));
                return root.get("userId").in(reported);
            };
        };
    }

    public static Specification<UserDO> mentorVerified(Boolean verified) {
        return verified == null ? null : (root, q, cb) -> cb.equal(root.get("mentorVerified"), verified);
    }

    public static Specification<UserDO> emailVerified(Boolean verified) {
        return verified == null ? null : (root, q, cb) -> cb.equal(root.get("isEmailVerified"), verified);
    }

    // ---------------------------------------------------------------- analysis filters

    /** "Last seen": last-active time, or the last login for users with no activity recorded yet. */
    public static Expression<Long> lastSeen(Root<UserDO> root, CriteriaBuilder cb) {
        return cb.coalesce(root.<Long>get("lastActiveAt"), root.<Long>get("lastLoginAt"));
    }

    public static Specification<UserDO> filter(UserFilter.Resolved f) {
        if (f == null) return null;
        return Specification.allOf(
                between("createdAt", f.joinedFrom(), f.joinedTo()),
                between("createdAt", f.joinedOnOrAfter(), f.joinedOnOrBefore()),
                seenBetween(f.activeFrom(), f.activeTo()),
                activity(f.activity(), f.activeSince()),
                equalsIgnoreCase("city", f.city()),
                equalsIgnoreCase("state", f.state()),
                equalsIgnoreCase("country", f.country()),
                equalsIgnoreCase("gender", f.gender()),
                userType(f.userType()),
                hasPaid(f.hasPaid()),
                hasBookedSession(f.hasBookedSession()),
                googleAccount(f.googleAccount()));
    }

    public static Specification<UserDO> between(String field, Long from, Long to) {
        if (from == null && to == null) return null;
        return (root, q, cb) -> {
            Path<Long> v = root.get(field);
            if (from == null) return cb.lessThanOrEqualTo(v, to);
            if (to == null) return cb.greaterThanOrEqualTo(v, from);
            return cb.between(v, from, to);
        };
    }

    public static Specification<UserDO> seenBetween(Long from, Long to) {
        if (from == null && to == null) return null;
        return (root, q, cb) -> {
            Expression<Long> seen = lastSeen(root, cb);
            if (from == null) return cb.lessThanOrEqualTo(seen, to);
            if (to == null) return cb.greaterThanOrEqualTo(seen, from);
            return cb.between(seen, from, to);
        };
    }

    public static Specification<UserDO> activity(UserFilter.Activity activity, long activeSince) {
        return switch (activity == null ? UserFilter.Activity.ALL : activity) {
            case ALL -> null;
            case ACTIVE -> (root, q, cb) -> cb.greaterThanOrEqualTo(lastSeen(root, cb), activeSince);
            case INACTIVE -> (root, q, cb) -> {
                Expression<Long> seen = lastSeen(root, cb);
                return cb.or(cb.isNull(seen), cb.lessThan(seen, activeSince));
            };
            case NEVER_RETURNED -> (root, q, cb) -> {
                Expression<Long> seen = lastSeen(root, cb);
                return cb.or(cb.isNull(seen),
                        cb.lessThanOrEqualTo(seen, cb.sum(cb.coalesce(root.<Long>get("createdAt"), 0L), UserFilter.DAY_MS)));
            };
        };
    }

    public static Specification<UserDO> equalsIgnoreCase(String field, String value) {
        return value == null ? null
                : (root, q, cb) -> cb.equal(cb.lower(cb.trim(root.get(field))), value.toLowerCase(Locale.ROOT));
    }

    public static Specification<UserDO> userType(UserFilter.UserType type) {
        return switch (type == null ? UserFilter.UserType.ALL : type) {
            case ALL -> null;
            case MENTOR -> (root, q, cb) -> cb.isTrue(root.get("mentorVerified"));
            case LEARNER -> (root, q, cb) -> cb.isFalse(root.get("mentorVerified"));
        };
    }

    public static Specification<UserDO> hasPaid(Boolean paid) {
        if (paid == null) return null;
        return (root, q, cb) -> {
            Subquery<Long> payers = q.subquery(Long.class);
            Root<PaymentDO> p = payers.from(PaymentDO.class);
            Expression<String> status = cb.upper(cb.trim(p.get("paymentStatus")));
            payers.select(p.get("paymentByUserDO").get("userId"))
                    .where(status.in(PaymentFigures.PAID_STATUSES), cb.isNotNull(p.get("paymentTime")), cb.isNotNull(p.get("paymentByUserDO")));
            return paid ? root.get("userId").in(payers) : cb.not(root.get("userId").in(payers));
        };
    }

    public static Specification<UserDO> hasBookedSession(Boolean booked) {
        if (booked == null) return null;
        return (root, q, cb) -> {
            Subquery<Long> learners = q.subquery(Long.class);
            Root<LiveSessionDO> s = learners.from(LiveSessionDO.class);
            learners.select(s.get("learner").get("userId")).where(cb.isNotNull(s.get("learner")));
            return booked ? root.get("userId").in(learners) : cb.not(root.get("userId").in(learners));
        };
    }

    public static Specification<UserDO> googleAccount(Boolean google) {
        return google == null ? null
                : (root, q, cb) -> google ? cb.isNotNull(root.get("googleId")) : cb.isNull(root.get("googleId"));
    }
}
