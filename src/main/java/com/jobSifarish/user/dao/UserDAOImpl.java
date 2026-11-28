package com.jobSifarish.user.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class UserDAOImpl implements UserSuggestionQueryRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Object[]> getUserListFromAdvFilter(Long userId, String fullName, String location, String skillList,
                                                   String companyName, Boolean availableForSession,
                                                   Boolean isVerifiedForLiveSession, String ratingValue,
                                                   int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT DISTINCT ")
           .append("ud.user_id, ud.email_address, ud.full_name, ud.profile_image_url, ")
           .append("ud.city, ud.job_profile_name, wpd.designation, wpd.company_name, ")
           .append("ud.cover_image_url, cu.isConnected, cu.requestAction, cu.requestId, ")
           .append("ud.available_for_session, ud.mentor_verified, ud.over_all_rating ")
           .append("FROM userdo ud ");

        buildJoinsAndWhere(sql, userId, fullName, location, skillList, companyName,
                availableForSession, isVerifiedForLiveSession, ratingValue);

        sql.append(" ORDER BY ud.user_id ASC ");

        Query query = entityManager.createNativeQuery(sql.toString());
        bindParameters(query, userId, fullName, location, skillList, companyName,
                availableForSession, isVerifiedForLiveSession, ratingValue);

        int offset = Math.max(0, pageNo) * pageSize;
        query.setFirstResult(offset);
        query.setMaxResults(pageSize);

        @SuppressWarnings("unchecked")
        List<Object[]> results = query.getResultList();
        return results != null ? results : new ArrayList<>();
    }

    @Override
    public int getUserCountFromAdvFilter(Long userId, String fullName, String location, String skillList,
                                         String companyName, Boolean availableForSession,
                                         Boolean isVerifiedForLiveSession, String ratingValue) {
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT COUNT(DISTINCT ud.user_id) FROM userdo ud ");

        buildJoinsAndWhere(sql, userId, fullName, location, skillList, companyName,
                availableForSession, isVerifiedForLiveSession, ratingValue);

        Query query = entityManager.createNativeQuery(sql.toString());
        bindParameters(query, userId, fullName, location, skillList, companyName,
                availableForSession, isVerifiedForLiveSession, ratingValue);

        Number count = (Number) query.getSingleResult();
        return count != null ? count.intValue() : 0;
    }

    private void buildJoinsAndWhere(StringBuilder sql, Long userId, String fullName, String location,
                                    String skillList, String companyName, Boolean availableForSession,
                                    Boolean isVerifiedForLiveSession, String ratingValue) {
        // Skill join if searching or filtering by skill
        sql.append("LEFT JOIN skill_setdo sd ON ud.user_id = sd.userdo_user_id ");

        // Subquery join for latest professional profile
        sql.append("LEFT JOIN ( ")
           .append("  SELECT pd.professional_id, pd.userdo_user_id AS userId, pd.designation, pd.company_name, pd.location ")
           .append("  FROM professionaldo pd ")
           .append("  INNER JOIN ( ")
           .append("    SELECT MAX(professional_id) AS max_id ")
           .append("    FROM professionaldo GROUP BY userdo_user_id ")
           .append("  ) max_pd ON pd.professional_id = max_pd.max_id ")
           .append(") wpd ON wpd.userId = ud.user_id ");

        // Dynamic Subquery for connection status with calling user
        if (userId != null && userId > 0) {
            sql.append("LEFT JOIN ( ")
               .append("  SELECT friend_list_id AS requestId, userdo_user_id AS conUserId, is_accepted AS isConnected, 'sent' AS requestAction ")
               .append("  FROM user_friend_listdo WHERE requested_user_user_id = :userId ")
               .append("  UNION ALL ")
               .append("  SELECT friend_list_id AS requestId, requested_user_user_id AS conUserId, is_accepted AS isConnected, 'recv' AS requestAction ")
               .append("  FROM user_friend_listdo WHERE userdo_user_id = :userId ")
               .append(") cu ON ud.user_id = cu.conUserId ");
        } else {
            sql.append("LEFT JOIN ( ")
               .append("  SELECT CAST(NULL AS UNSIGNED) AS requestId, CAST(NULL AS UNSIGNED) AS conUserId, ")
               .append("         CAST(NULL AS UNSIGNED) AS isConnected, CAST(NULL AS CHAR) AS requestAction ")
               .append(") cu ON 1=0 ");
        }

        // Where conditions
        sql.append("WHERE ud.is_user_blocked = 0 ");

        if (userId != null && userId > 0) {
            sql.append("AND ud.user_id != :userId ");
        }

        if (fullName != null && !fullName.trim().isEmpty()) {
            sql.append("AND ( ")
               .append("  ud.full_name LIKE :searchKey OR ")
               .append("  ud.job_profile_name LIKE :searchKey OR ")
               .append("  sd.skill LIKE :searchKey OR ")
               .append("  ud.city LIKE :searchKey OR ")
               .append("  wpd.designation LIKE :searchKey OR ")
               .append("  wpd.company_name LIKE :searchKey OR ")
               .append("  wpd.location LIKE :searchKey ")
               .append(") ");
        }

        if (skillList != null && !skillList.trim().isEmpty()) {
            sql.append("AND FIND_IN_SET(sd.skill, :skillList) > 0 ");
        }

        if (location != null && !location.trim().isEmpty()) {
            sql.append("AND (FIND_IN_SET(wpd.location, :location) > 0 OR FIND_IN_SET(ud.city, :location) > 0) ");
        }

        if (companyName != null && !companyName.trim().isEmpty()) {
            sql.append("AND wpd.company_name LIKE :companyName ");
        }

        if (availableForSession != null) {
            sql.append("AND ud.available_for_session = :availableForSession ");
        }

        if (isVerifiedForLiveSession != null) {
            sql.append("AND ud.mentor_verified = :isVerifiedForLiveSession ");
        }

        if (ratingValue != null && !ratingValue.trim().isEmpty()) {
            sql.append("AND ud.over_all_rating >= :ratingValue ");
        }
    }

    private void bindParameters(Query query, Long userId, String fullName, String location,
                                String skillList, String companyName, Boolean availableForSession,
                                Boolean isVerifiedForLiveSession, String ratingValue) {
        if (userId != null && userId > 0) {
            query.setParameter("userId", userId);
        }
        if (fullName != null && !fullName.trim().isEmpty()) {
            query.setParameter("searchKey", "%" + fullName.trim() + "%");
        }
        if (skillList != null && !skillList.trim().isEmpty()) {
            query.setParameter("skillList", skillList.trim());
        }
        if (location != null && !location.trim().isEmpty()) {
            query.setParameter("location", location.trim());
        }
        if (companyName != null && !companyName.trim().isEmpty()) {
            query.setParameter("companyName", "%" + companyName.trim() + "%");
        }
        if (availableForSession != null) {
            query.setParameter("availableForSession", availableForSession);
        }
        if (isVerifiedForLiveSession != null) {
            query.setParameter("isVerifiedForLiveSession", isVerifiedForLiveSession);
        }
        if (ratingValue != null && !ratingValue.trim().isEmpty()) {
            try {
                query.setParameter("ratingValue", Double.parseDouble(ratingValue.trim()));
            } catch (Exception e) {
                query.setParameter("ratingValue", ratingValue.trim());
            }
        }
    }
}
