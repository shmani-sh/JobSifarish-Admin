package com.jobSifarish.specification;

import com.jobSifarish.user.dto.UserSearchFilterRequest;
import com.jobSifarish.user.entity.EducationDetailDO;
import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * High-performance, type-safe Dynamic Query Builder for full-fledged user search.
 * Uses correlated EXISTS subqueries to prevent Cartesian product and table-locking overhead.
 */
public class UserSearchSpecification {

    public static Specification<UserDO> buildSearchSpec(
            Long currentUserId,
            List<Long> excludedBlockedUserIds,
            UserSearchFilterRequest filter) {

        return (Root<UserDO> root, CriteriaQuery<?> query, CriteriaBuilder cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Exclude self
            if (currentUserId != null) {
                predicates.add(cb.notEqual(root.get("userId"), currentUserId));
            }

            // 2. Only active & verified profiles
            predicates.add(cb.isFalse(root.get("isUserBlocked")));
            predicates.add(cb.isTrue(root.get("isEmailVerified")));

            // 3. Exclude mutually blocked users
            if (excludedBlockedUserIds != null && !excludedBlockedUserIds.isEmpty()) {
                predicates.add(cb.not(root.get("userId").in(excludedBlockedUserIds)));
            }

            if (filter != null) {
                // 4. Single global searchKey matching ANY column
                if (filter.getSearchKey() != null && !filter.getSearchKey().trim().isEmpty()) {
                    String pattern = "%" + filter.getSearchKey().trim().toLowerCase() + "%";

                    List<Predicate> orPredicates = new ArrayList<>();
                    orPredicates.add(cb.like(cb.lower(root.get("fullName")), pattern));
                    orPredicates.add(cb.like(cb.lower(root.get("emailAddress")), pattern));
                    orPredicates.add(cb.like(cb.lower(root.get("jobProfileName")), pattern));
                    orPredicates.add(cb.like(cb.lower(root.get("aboutMe")), pattern));
                    orPredicates.add(cb.like(cb.lower(root.get("city")), pattern));
                    orPredicates.add(cb.like(cb.lower(root.get("state")), pattern));

                    // Subquery: skills
                    Subquery<Integer> skillSub = query.subquery(Integer.class);
                    Root<SkillSetDO> skillRoot = skillSub.from(SkillSetDO.class);
                    skillSub.select(cb.literal(1));
                    skillSub.where(
                            cb.equal(skillRoot.get("userDO"), root),
                            cb.like(cb.lower(skillRoot.get("skill")), pattern)
                    );
                    orPredicates.add(cb.exists(skillSub));

                    // Subquery: companies & designations
                    Subquery<Integer> profSub = query.subquery(Integer.class);
                    Root<ProfessionalDO> profRoot = profSub.from(ProfessionalDO.class);
                    profSub.select(cb.literal(1));
                    profSub.where(
                            cb.equal(profRoot.get("userDO"), root),
                            cb.or(
                                    cb.like(cb.lower(profRoot.get("companyName")), pattern),
                                    cb.like(cb.lower(profRoot.get("designation")), pattern)
                            )
                    );
                    orPredicates.add(cb.exists(profSub));

                    // Subquery: educations / schools
                    Subquery<Integer> eduSub = query.subquery(Integer.class);
                    Root<EducationDetailDO> eduRoot = eduSub.from(EducationDetailDO.class);
                    eduSub.select(cb.literal(1));
                    eduSub.where(
                            cb.equal(eduRoot.get("userDO"), root),
                            cb.like(cb.lower(eduRoot.get("schoolName")), pattern)
                    );
                    orPredicates.add(cb.exists(eduSub));

                    predicates.add(cb.or(orPredicates.toArray(new Predicate[0])));
                }

                // 5. Advance filter: locations (cities or states)
                if (filter.getLocations() != null && !filter.getLocations().isEmpty()) {
                    List<String> cleanLocations = filter.getLocations().stream()
                            .filter(l -> l != null && !l.trim().isEmpty())
                            .map(String::trim)
                            .toList();
                    if (!cleanLocations.isEmpty()) {
                        predicates.add(cb.or(
                                root.get("city").in(cleanLocations),
                                root.get("state").in(cleanLocations)
                        ));
                    }
                }

                // 6. Advance filter: skills
                if (filter.getSkills() != null && !filter.getSkills().isEmpty()) {
                    List<String> cleanSkills = filter.getSkills().stream()
                            .filter(s -> s != null && !s.trim().isEmpty())
                            .map(String::trim)
                            .toList();
                    if (!cleanSkills.isEmpty()) {
                        Subquery<Integer> skillAdvSub = query.subquery(Integer.class);
                        Root<SkillSetDO> sRoot = skillAdvSub.from(SkillSetDO.class);
                        skillAdvSub.select(cb.literal(1));
                        skillAdvSub.where(
                                cb.equal(sRoot.get("userDO"), root),
                                sRoot.get("skill").in(cleanSkills)
                        );
                        predicates.add(cb.exists(skillAdvSub));
                    }
                }

                // 7. Advance filter: companies
                if (filter.getCompanies() != null && !filter.getCompanies().isEmpty()) {
                    List<String> cleanCompanies = filter.getCompanies().stream()
                            .filter(c -> c != null && !c.trim().isEmpty())
                            .map(String::trim)
                            .toList();
                    if (!cleanCompanies.isEmpty()) {
                        Subquery<Integer> compAdvSub = query.subquery(Integer.class);
                        Root<ProfessionalDO> pRoot = compAdvSub.from(ProfessionalDO.class);
                        compAdvSub.select(cb.literal(1));
                        compAdvSub.where(
                                cb.equal(pRoot.get("userDO"), root),
                                pRoot.get("companyName").in(cleanCompanies)
                        );
                        predicates.add(cb.exists(compAdvSub));
                    }
                }

                // 8. Advance filter: educations
                if (filter.getEducations() != null && !filter.getEducations().isEmpty()) {
                    List<String> cleanEdu = filter.getEducations().stream()
                            .filter(e -> e != null && !e.trim().isEmpty())
                            .map(String::trim)
                            .toList();
                    if (!cleanEdu.isEmpty()) {
                        Subquery<Integer> eduAdvSub = query.subquery(Integer.class);
                        Root<EducationDetailDO> eRoot = eduAdvSub.from(EducationDetailDO.class);
                        eduAdvSub.select(cb.literal(1));
                        eduAdvSub.where(
                                cb.equal(eRoot.get("userDO"), root),
                                eRoot.get("schoolName").in(cleanEdu)
                        );
                        predicates.add(cb.exists(eduAdvSub));
                    }
                }

                // 9. Advance filter: availableForSession
                if (filter.getAvailableForSession() != null) {
                    predicates.add(cb.equal(root.get("availableForSession"), filter.getAvailableForSession()));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
