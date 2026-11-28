package com.jobSifarish.specification;

import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Clean, type-safe Spring Data JPA Specification Query Builder for User searches.
 * Replaces complex, heavy stored procedures and temporary tables.
 */
public class UserSpecification {

    /**
     * Combines all dynamic filters into a single type-safe JPA Specification.
     */
    public static Specification<UserDO> filterUsers(
            Long excludeUserId,
            String searchText,
            String locationSet,
            String skillList,
            String companyName,
            Boolean availableForSession,
            Boolean isVerifiedForLiveSession,
            String ratingValue) {

        return (Root<UserDO> root, CriteriaQuery<?> query, CriteriaBuilder cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Only active / unblocked users
            predicates.add(cb.isFalse(root.get("isUserBlocked")));

            // 2. Exclude the requesting user
            if (excludeUserId != null && excludeUserId > 0) {
                predicates.add(cb.notEqual(root.get("userId"), excludeUserId));
            }

            // 3. Search text matching across multiple attributes
            if (searchText != null && !searchText.trim().isEmpty()) {
                String pattern = "%" + searchText.trim().toLowerCase() + "%";

                Join<UserDO, SkillSetDO> skillJoin = root.join("skillSetDOs", JoinType.LEFT);
                Join<UserDO, ProfessionalDO> profJoin = root.join("professionalDOs", JoinType.LEFT);

                Predicate nameLike = cb.like(cb.lower(root.get("fullName")), pattern);
                Predicate jobProfileLike = cb.like(cb.lower(root.get("jobProfileName")), pattern);
                Predicate cityLike = cb.like(cb.lower(root.get("city")), pattern);
                Predicate skillLike = cb.like(cb.lower(skillJoin.get("skill")), pattern);
                Predicate designationLike = cb.like(cb.lower(profJoin.get("designation")), pattern);
                Predicate companyLike = cb.like(cb.lower(profJoin.get("companyName")), pattern);
                Predicate locationLike = cb.like(cb.lower(profJoin.get("location")), pattern);

                predicates.add(cb.or(nameLike, jobProfileLike, cityLike, skillLike, designationLike, companyLike, locationLike));
            }

            // 4. Exact Skills filter
            if (skillList != null && !skillList.trim().isEmpty()) {
                List<String> skills = Arrays.stream(skillList.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList());

                if (!skills.isEmpty()) {
                    Join<UserDO, SkillSetDO> skillJoin = root.join("skillSetDOs", JoinType.LEFT);
                    predicates.add(skillJoin.get("skill").in(skills));
                }
            }

            // 5. Location filter (user city or professional location)
            if (locationSet != null && !locationSet.trim().isEmpty()) {
                List<String> locations = Arrays.stream(locationSet.split(","))
                        .map(String::trim)
                        .filter(l -> !l.isEmpty())
                        .collect(Collectors.toList());

                if (!locations.isEmpty()) {
                    Join<UserDO, ProfessionalDO> profJoin = root.join("professionalDOs", JoinType.LEFT);
                    Predicate cityIn = root.get("city").in(locations);
                    Predicate profLocationIn = profJoin.get("location").in(locations);
                    predicates.add(cb.or(cityIn, profLocationIn));
                }
            }

            // 6. Company filter
            if (companyName != null && !companyName.trim().isEmpty()) {
                Join<UserDO, ProfessionalDO> profJoin = root.join("professionalDOs", JoinType.LEFT);
                predicates.add(cb.like(cb.lower(profJoin.get("companyName")), "%" + companyName.trim().toLowerCase() + "%"));
            }

            // 7. Live Session Availability filter
            if (availableForSession != null) {
                predicates.add(cb.equal(root.get("availableForSession"), availableForSession));
            }

            // 8. Live Session Verification filter
            if (isVerifiedForLiveSession != null) {
                predicates.add(cb.equal(root.get("mentorVerified"), isVerifiedForLiveSession));
            }

            // 9. Overall Rating filter
            if (ratingValue != null && !ratingValue.trim().isEmpty()) {
                try {
                    double minRating = Double.parseDouble(ratingValue.trim());
                    predicates.add(cb.greaterThanOrEqualTo(root.get("overAllRating"), minRating));
                } catch (NumberFormatException ignored) {}
            }

            // Ensure distinct records when joins are present
            if (query != null) {
                query.distinct(true);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
