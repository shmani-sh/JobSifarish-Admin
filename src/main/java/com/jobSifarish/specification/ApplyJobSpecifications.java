package com.jobSifarish.specification;

import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.job.entity.ApplyJobDO;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;
import static com.jobSifarish.specification.SpecificationSupport.hasText;

/**
 * Query specifications for platform-wide {@link ApplyJobDO} job applications.
 */
public final class ApplyJobSpecifications {

    private ApplyJobSpecifications() {
    }

    public static Specification<ApplyJobDO> matching(String query, ApplicationStage stage) {
        return Specification.allOf(stage(stage), keyword(query));
    }

    public static Specification<ApplyJobDO> stage(ApplicationStage stage) {
        if (stage == null) {
            return null;
        }
        return (root, q, cb) -> stage == ApplicationStage.APPLIED
                ? cb.or(cb.equal(root.get("stage"), ApplicationStage.APPLIED), cb.isNull(root.get("stage")))
                : cb.equal(root.get("stage"), stage);
    }

    public static Specification<ApplyJobDO> keyword(String keyword) {
        if (!hasText(keyword)) {
            return null;
        }
        return (root, q, cb) -> {
            Join<Object, Object> candidate = root.join("jobAppliedBy", JoinType.LEFT);
            Join<Object, Object> job = root.join("jobDO", JoinType.LEFT);
            return anyContainsIgnoreCase(cb, keyword,
                    candidate.get("fullName"), candidate.get("emailAddress"),
                    job.get("jobTitle"), job.get("companyName"));
        };
    }
}
