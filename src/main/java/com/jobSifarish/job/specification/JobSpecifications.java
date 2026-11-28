package com.jobSifarish.job.specification;

import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dto.JobSearchFilterDTO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobTypeDO;
import com.jobSifarish.user.entity.SkillSetDO;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Enterprise JPA Criteria Specifications for Database-Agnostic,
 * Type-Safe, SQL-Injection-Proof Job Search.
 */
public final class JobSpecifications {

    private JobSpecifications() {
    }

    public static Specification<JobDO> buildSearchSpecification(JobSearchFilterDTO filter, Long excludeUserId) {
        return (Root<JobDO> root, CriteriaQuery<?> query, CriteriaBuilder cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Only ACTIVE jobs by default
            predicates.add(cb.equal(root.get("status"), JobStatus.ACTIVE));

            // 2. Exclude logged-in user's own posted jobs from public candidate search if specified
            if (excludeUserId != null && excludeUserId > 0) {
                predicates.add(cb.notEqual(root.get("userDO").get("userId"), excludeUserId));
            }

            // 3. Keyword query across title, company, description, role & responsibility, or stream
            if (filter.getQuery() != null && !filter.getQuery().trim().isEmpty()) {
                String keywordPattern = "%" + filter.getQuery().trim().toLowerCase() + "%";
                Predicate titleMatch = cb.like(cb.lower(root.get("jobTitle")), keywordPattern);
                Predicate companyMatch = cb.like(cb.lower(root.get("companyName")), keywordPattern);
                Predicate descMatch = cb.like(cb.lower(root.get("description")), keywordPattern);
                Predicate roleMatch = cb.like(cb.lower(root.get("roleAndResponsibility")), keywordPattern);
                Predicate streamMatch = cb.like(cb.lower(root.get("jobStreams")), keywordPattern);
                predicates.add(cb.or(titleMatch, companyMatch, descMatch, roleMatch, streamMatch));
            }

            // 4. Location filter
            if (filter.getLocation() != null && !filter.getLocation().trim().isEmpty()) {
                String locationPattern = "%" + filter.getLocation().trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("location")), locationPattern));
            }

            // 5. Workplace Type filter ("REMOTE", "HYBRID", "ON_SITE")
            if (filter.getWorkplaceType() != null && !filter.getWorkplaceType().trim().isEmpty()) {
                predicates.add(cb.equal(cb.upper(root.get("workplaceType")), filter.getWorkplaceType().trim().toUpperCase()));
            }

            // 6. Job Stream filter
            if (filter.getJobStream() != null && !filter.getJobStream().trim().isEmpty()) {
                String streamPattern = "%" + filter.getJobStream().trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("jobStreams")), streamPattern));
            }

            // 7. Experience Range
            if (filter.getMinExp() != null && filter.getMinExp() >= 0) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("expRequired"), filter.getMinExp()));
            }
            if (filter.getMaxExp() != null && filter.getMaxExp() >= 0) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expRequired"), filter.getMaxExp()));
            }

            // 8. Job Types filter
            if (filter.getJobTypes() != null && !filter.getJobTypes().isEmpty()) {
                Join<JobDO, JobTypeDO> jobTypeJoin = root.join("jobType", JoinType.LEFT);
                List<Predicate> typePredicates = new ArrayList<>();
                for (String type : filter.getJobTypes()) {
                    if (type != null && !type.trim().isEmpty()) {
                        typePredicates.add(cb.like(cb.lower(jobTypeJoin.get("jobType")), "%" + type.trim().toLowerCase() + "%"));
                    }
                }
                if (!typePredicates.isEmpty()) {
                    predicates.add(cb.or(typePredicates.toArray(new Predicate[0])));
                }
            }

            // 9. Skills filter
            if (filter.getSkills() != null && !filter.getSkills().isEmpty()) {
                Join<JobDO, SkillSetDO> skillJoin = root.join("skillSetDOs", JoinType.LEFT);
                List<Predicate> skillPredicates = new ArrayList<>();
                for (String skill : filter.getSkills()) {
                    if (skill != null && !skill.trim().isEmpty()) {
                        skillPredicates.add(cb.like(cb.lower(skillJoin.get("skill")), "%" + skill.trim().toLowerCase() + "%"));
                    }
                }
                if (!skillPredicates.isEmpty()) {
                    predicates.add(cb.or(skillPredicates.toArray(new Predicate[0])));
                }
            }

            if (query != null) {
                query.distinct(true);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
