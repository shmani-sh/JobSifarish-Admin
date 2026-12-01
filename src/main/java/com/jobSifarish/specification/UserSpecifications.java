package com.jobSifarish.specification;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.specification.criteria.UserCriteria;
import com.jobSifarish.specification.criteria.UserCriteria.AccountState;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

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
}
