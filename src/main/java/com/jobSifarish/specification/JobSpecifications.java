package com.jobSifarish.specification;

import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.specification.criteria.JobCriteria;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;
import static com.jobSifarish.specification.SpecificationSupport.containsIgnoreCase;

/** Query building for {@link JobDO}. */
public final class JobSpecifications {

    private JobSpecifications() {
    }

    public static Specification<JobDO> matching(JobCriteria c) {
        return Specification.allOf(
                keyword(c.keyword()),
                status(c.status()),
                locationContains(c.location()),
                companyContains(c.company()));
    }

    /** Title, company or location contains the keyword. */
    public static Specification<JobDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> anyContainsIgnoreCase(cb, keyword,
                root.get("jobTitle"), root.get("companyName"), root.get("location"));
    }

    public static Specification<JobDO> status(JobStatus status) {
        return status == null ? null : (root, q, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<JobDO> locationContains(String location) {
        return location == null ? null : (root, q, cb) -> containsIgnoreCase(cb, root.get("location"), location);
    }

    public static Specification<JobDO> companyContains(String company) {
        return company == null ? null : (root, q, cb) -> containsIgnoreCase(cb, root.get("companyName"), company);
    }
}
