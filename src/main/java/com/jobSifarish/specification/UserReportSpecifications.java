package com.jobSifarish.specification;

import com.jobSifarish.specification.criteria.UserReportCriteria;
import com.jobSifarish.user.entity.ReportUserDO;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;
import static com.jobSifarish.specification.SpecificationSupport.equalsIgnoreCase;

/** Query building for {@link ReportUserDO} (reports raised against a user). */
public final class UserReportSpecifications {

    public static final java.util.List<String> OPEN_STATUSES = java.util.List.of("ACTIVE", "OPEN", "UNDER_REVIEW");

    private UserReportSpecifications() {
    }

    public static Specification<ReportUserDO> matching(UserReportCriteria c) {
        return Specification.allOf(
                status(c.status()),
                reportType(c.reportType()),
                keyword(c.keyword()));
    }

    public static Specification<ReportUserDO> status(String upperCaseStatus) {
        return upperCaseStatus == null ? null : (root, q, cb) -> equalsIgnoreCase(cb, root.get("status"), upperCaseStatus);
    }

    public static Specification<ReportUserDO> reportType(String upperCaseType) {
        return upperCaseType == null ? null : (root, q, cb) -> equalsIgnoreCase(cb, root.get("reportType"), upperCaseType);
    }

    /** Comment, type, or the reporter's / reported user's name or email contains the keyword. */
    public static Specification<ReportUserDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> {
            Join<Object, Object> reporter = root.join("reportedByUserDO", JoinType.LEFT);
            Join<Object, Object> reported = root.join("reportedToUserDO", JoinType.LEFT);
            return anyContainsIgnoreCase(cb, keyword,
                    root.get("reportComment"), root.get("reportType"),
                    reporter.get("fullName"), reporter.get("emailAddress"),
                    reported.get("fullName"), reported.get("emailAddress"));
        };
    }

    /** {@code true}: waiting for a decision; {@code false}: decided; {@code null}: all. */
    public static Specification<ReportUserDO> open(Boolean open) {
        if (open == null) return null;
        return (root, q, cb) -> open
                ? cb.upper(root.get("status")).in(OPEN_STATUSES)
                : cb.not(cb.upper(root.get("status")).in(OPEN_STATUSES));
    }
}
