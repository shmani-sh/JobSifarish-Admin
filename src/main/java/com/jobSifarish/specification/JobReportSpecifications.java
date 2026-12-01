package com.jobSifarish.specification;

import com.jobSifarish.job.entity.JobReportDO;
import com.jobSifarish.specification.criteria.JobReportCriteria;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;
import static com.jobSifarish.specification.SpecificationSupport.equalsIgnoreCase;

/** Query building for {@link JobReportDO}. */
public final class JobReportSpecifications {

    private static final String OPEN_STATUS = "ACTIVE";

    private JobReportSpecifications() {
    }

    public static Specification<JobReportDO> matching(JobReportCriteria c) {
        return Specification.allOf(
                status(c.status()),
                job(c.jobId()),
                keyword(c.keyword()));
    }

    public static Specification<JobReportDO> status(String upperCaseStatus) {
        return upperCaseStatus == null ? null : (root, q, cb) -> equalsIgnoreCase(cb, root.get("status"), upperCaseStatus);
    }

    public static Specification<JobReportDO> job(Long jobId) {
        return jobId == null ? null : (root, q, cb) -> cb.equal(root.get("jobDO").get("jobId"), jobId);
    }

    /** Report comment, job title, company or reporter email contains the keyword. */
    public static Specification<JobReportDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> {
            Join<Object, Object> job = root.join("jobDO", JoinType.LEFT);
            Join<Object, Object> reporter = root.join("jobReportedBy", JoinType.LEFT);
            return anyContainsIgnoreCase(cb, keyword,
                    root.get("comments"), job.get("jobTitle"), job.get("companyName"), reporter.get("emailAddress"));
        };
    }

    /** {@code true}: waiting for a decision; {@code false}: decided; {@code null}: all. */
    public static Specification<JobReportDO> open(Boolean open) {
        if (open == null) return null;
        return (root, q, cb) -> open
                ? cb.equal(root.get("status"), OPEN_STATUS)
                : cb.notEqual(root.get("status"), OPEN_STATUS);
    }
}
