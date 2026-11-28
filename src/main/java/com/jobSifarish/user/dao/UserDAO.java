package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserDAO extends JpaRepository<UserDO, Long>, JpaSpecificationExecutor<UserDO>, UserSuggestionQueryRepository {
    long countByMentorVerifiedTrue();
    long countByUserBlockedTrue();


    @Query("select u from UserDO u where u.userId = :userId")
    Optional<UserDO> findByIdWithFullProfile(@Param("userId") Long userId);

    @Query("select u from UserDO u where u.emailAddress = ?1")
    UserDO findByEmailAddress(String userName);

    @Query("select u from UserDO u where u.emailAddress = ?1 and u.isEmailVerified = false")
    UserDO getUserByEmailNotVerified(String userName);

    @Query("select u from UserDO u where u.emailAddress = ?1 and u.isEmailVerified = true")
    UserDO findByEmailAddressVerified(String userName);

    @Query("select u from UserDO u where u.mobileNumber = :mobileNumber")
    Optional<UserDO> findByMobileNumber(@Param("mobileNumber") String mobileNumber);

    boolean existsByMobileNumber(String mobileNumber);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.profileImageUrl = :profileImagePath WHERE (usd.userId = :userId)")
    int updateProfileImagePath(Long userId, String profileImagePath);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.language = :language WHERE (usd.userId = :userId)")
    int updateLanguage(Long userId, String language);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.coverImageUrl = :coverImageUrlPath WHERE (usd.userId = :userId)")
    int updateCoverImagePath(Long userId, String coverImageUrlPath);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.overAllRating = :ratingValue WHERE (usd.userId = :userId)")
    void updateUserRating(Long userId, double ratingValue);

    @Query(" from UserDO u WHERE u.fullName = ?1 OR u.city = ?2")
    List<UserDO> findByFullNameOrCity(String nameString, String locationStringl);

    @Query(nativeQuery = true, value = "select distinct user_id, email_address from userdo where user_id in ( "
            + "SELECT userdo_user_id FROM user_friend_listdo where requested_user_user_id in (:userId)  and is_accepted in (true)) "
            + "or user_id in (SELECT requested_user_user_id FROM user_friend_listdo where userdo_user_id in (:userId)  and is_accepted in (true))")
    List<Object[]> getFriendUserIdList(Long userId);

    @Query(nativeQuery = true, value = "call userMasterSearchCount(?1, ?2)")
    int userMasterSearchCount(Long userId, String searchKey);

    @Query(nativeQuery = true, value = "call userMasterSearchList(?1, ?2, ?3, ?4)")
    List<Object[]> userMasterSearchList(Long userId, String searchKey, int pageNo, int recordSize);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.mentorVerified = :isApproved WHERE (usd.userId = :userId)")
    int updateProfileForLiveSession(Long userId, boolean isApproved);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.isUserBlocked = :isUserBlocked WHERE (usd.userId = :userId)")
    int blockUserOrActive(Long userId, boolean isUserBlocked);

    @Query("from UserDO ud where ud.userId in (select rud.reportedToUserDO.userId from ReportUserDO rud)")
    Page<UserDO> getReportedUserList(Pageable pageRequest);

    @Transactional
    @Modifying
    @Query("UPDATE UserDO usd SET usd.availableForSession = :isAvailable WHERE (usd.userId = :userId)")
    int updateAvailablityForLiveSession(Long userId, boolean isAvailable);

    // =========================================================================
    // Tier 1 Candidate Retrieval Methods (Clean Index Seeks, Zero File sort)
    // =========================================================================
    @Query("SELECT u FROM UserDO u WHERE u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND LOWER(u.jobProfileName) = LOWER(:jobProfile) " +
            "ORDER BY u.overAllRating DESC, u.userId DESC")
    List<UserDO> findTopCandidatesByJobProfile(@Param("jobProfile") String jobProfile, Pageable pageable);

    @Query("SELECT u FROM UserDO u WHERE u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND LOWER(u.city) = LOWER(:city) " +
            "ORDER BY u.overAllRating DESC, u.userId DESC")
    List<UserDO> findTopCandidatesByCity(@Param("city") String city, Pageable pageable);

    @Query("SELECT u FROM UserDO u WHERE u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND u.availableForSession = true " +
            "ORDER BY u.overAllRating DESC, u.userId DESC")
    List<UserDO> findTopCandidatesOpenForLiveSession(Pageable pageable);

    @Query("SELECT u FROM UserDO u WHERE u.isEmailVerified = true AND u.isUserBlocked = false " +
            "ORDER BY u.overAllRating DESC, u.userId DESC")
    List<UserDO> findTopCandidatesFallback(Pageable pageable);

    @Query("SELECT u FROM UserDO u WHERE u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.jobProfileName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.city) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "ORDER BY u.overAllRating DESC, u.userId DESC")
    List<UserDO> searchTopCandidates(@Param("query") String query, Pageable pageable);

    // =========================================================================
    // Legacy / Full-Table Queries (Retained for Backwards Compatibility)
    // =========================================================================
    @Query(value = "SELECT u FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
            "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
            "ORDER BY u.overAllRating DESC, u.userId DESC",
            countQuery = "SELECT COUNT(u) FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
                    "AND u.isEmailVerified = true AND u.isUserBlocked = false")
    Page<UserDO> findSuggestedUsers(@Param("excludedUserIds") Collection<Long> excludedUserIds, Pageable pageable);

    @Query(value = "SELECT u FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
            "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.jobProfileName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.city) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "ORDER BY u.overAllRating DESC, u.userId DESC",
            countQuery = "SELECT COUNT(u) FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
                    "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
                    "AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
                    "  OR LOWER(u.jobProfileName) LIKE LOWER(CONCAT('%', :query, '%')) " +
                    "  OR LOWER(u.city) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<UserDO> searchSuggestedUsers(@Param("excludedUserIds") Collection<Long> excludedUserIds,
                                      @Param("query") String query,
                                      Pageable pageable);

    @Query(value = "SELECT u FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
            "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
            "ORDER BY " +
            "CASE WHEN :myJobProfile IS NOT NULL AND LOWER(u.jobProfileName) = LOWER(:myJobProfile) THEN 100 ELSE 0 END DESC, " +
            "CASE WHEN u.availableForSession = true THEN 40 ELSE 0 END DESC, " +
            "u.overAllRating DESC, u.userId DESC",
            countQuery = "SELECT COUNT(u) FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
                    "AND u.isEmailVerified = true AND u.isUserBlocked = false")
    Page<UserDO> findRankedSuggestedUsers(
            @Param("excludedUserIds") Collection<Long> excludedUserIds,
            @Param("myJobProfile") String myJobProfile,
            Pageable pageable);

    @Query(value = "SELECT u FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
            "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
            "AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.jobProfileName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "  OR LOWER(u.city) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "ORDER BY " +
            "CASE WHEN :myJobProfile IS NOT NULL AND LOWER(u.jobProfileName) = LOWER(:myJobProfile) THEN 100 ELSE 0 END DESC, " +
            "CASE WHEN u.availableForSession = true THEN 40 ELSE 0 END DESC, " +
            "u.overAllRating DESC, u.userId DESC",
            countQuery = "SELECT COUNT(u) FROM UserDO u WHERE u.userId NOT IN (:excludedUserIds) " +
                    "AND u.isEmailVerified = true AND u.isUserBlocked = false " +
                    "AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
                    "  OR LOWER(u.jobProfileName) LIKE LOWER(CONCAT('%', :query, '%')) " +
                    "  OR LOWER(u.city) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<UserDO> searchRankedSuggestedUsers(
            @Param("excludedUserIds") Collection<Long> excludedUserIds,
            @Param("query") String query,
            @Param("myJobProfile") String myJobProfile,
            Pageable pageable);
}
