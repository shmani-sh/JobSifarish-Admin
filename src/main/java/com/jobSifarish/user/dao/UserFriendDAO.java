package com.jobSifarish.user.dao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;

@Repository
public interface UserFriendDAO
		extends JpaRepository<UserFriendListDO, Long>, JpaSpecificationExecutor<UserFriendListDO> {

	@Query("select ufd from UserFriendListDO ufd where "
			+ "(ufd.requestedUser = :userDO and ufd.userDO = :recieverUserDO) or "
			+ "(ufd.requestedUser = :recieverUserDO and ufd.userDO = :userDO)")
	public UserFriendListDO findRequestedUserDO(@Param("userDO") UserDO userDO, @Param("recieverUserDO") UserDO recieverUserDO);

	@Query("select ufd from UserFriendListDO ufd where ufd.userDO = :userDO and ufd.requestedUser = :recieverUserDO")
	public UserFriendListDO getRequestedUserDO(@Param("userDO") UserDO userDO, @Param("recieverUserDO") UserDO recieverUserDO);

	@Query("select count(ufd) from UserFriendListDO ufd where ufd.requestedUser = :userDO and ufd.isAccepted = false")
	public int getRequestReceivedCount(@Param("userDO") UserDO userDO);

	@Query(value = "select ufd from UserFriendListDO ufd join fetch ufd.userDO join fetch ufd.requestedUser "
			+ "where ufd.requestedUser = :userDO and ufd.isAccepted = false order by ufd.createdAt desc",
			countQuery = "select count(ufd) from UserFriendListDO ufd "
			+ "where ufd.requestedUser = :userDO and ufd.isAccepted = false")
	public Page<UserFriendListDO> getRequestReceivedList(@Param("userDO") UserDO userDO, Pageable pageRequest);

	@Query("select count(ufd) from UserFriendListDO ufd where (ufd.userDO = :userDO or ufd.requestedUser = :userDO) and ufd.isAccepted = true")
	public int getFriendCount(@Param("userDO") UserDO userDO);

	@Query(value = "select ufd from UserFriendListDO ufd join fetch ufd.userDO join fetch ufd.requestedUser "
			+ "where (ufd.userDO = :userDO or ufd.requestedUser = :userDO) and ufd.isAccepted = true order by ufd.connectedAt desc",
			countQuery = "select count(ufd) from UserFriendListDO ufd "
			+ "where (ufd.userDO = :userDO or ufd.requestedUser = :userDO) and ufd.isAccepted = true")
	public Page<UserFriendListDO> getFriendList(@Param("userDO") UserDO userDO, Pageable pageRequest);

	@Query("select count(ufd) from UserFriendListDO ufd where ufd.userDO = :userDO and ufd.isAccepted = false")
	public int getSendReceivedCount(@Param("userDO") UserDO userDO);

	@Query(value = "select ufd from UserFriendListDO ufd join fetch ufd.userDO join fetch ufd.requestedUser "
			+ "where ufd.userDO = :userDO and ufd.isAccepted = false order by ufd.createdAt desc",
			countQuery = "select count(ufd) from UserFriendListDO ufd "
			+ "where ufd.userDO = :userDO and ufd.isAccepted = false")
	public Page<UserFriendListDO> getRequestSendList(@Param("userDO") UserDO userDO, Pageable pageRequest);

	@Query("select ufd from UserFriendListDO ufd where (ufd.userDO = :userDO or ufd.requestedUser = :userDO) and ufd.isAccepted = true")
	public List<UserFriendListDO> getUserFriendList(@Param("userDO") UserDO userDO);

	@Query("from UserFriendListDO ufd where ufd.friendListId = :requestId")
	public UserFriendListDO getUserFriend(@Param("requestId") Long requestId);

	@Query(value = "select ufd from UserFriendListDO ufd join fetch ufd.userDO join fetch ufd.requestedUser where "
			+ "((ufd.userDO = :userDO and lower(ufd.requestedUser.fullName) like lower(concat('%', :query, '%'))) or "
			+ " (ufd.requestedUser = :userDO and lower(ufd.userDO.fullName) like lower(concat('%', :query, '%')))) "
			+ "and ufd.isAccepted = true order by ufd.connectedAt desc",
			countQuery = "select count(ufd) from UserFriendListDO ufd where "
			+ "((ufd.userDO = :userDO and lower(ufd.requestedUser.fullName) like lower(concat('%', :query, '%'))) or "
			+ " (ufd.requestedUser = :userDO and lower(ufd.userDO.fullName) like lower(concat('%', :query, '%')))) "
			+ "and ufd.isAccepted = true")
	public Page<UserFriendListDO> searchActiveConnections(@Param("userDO") UserDO userDO, @Param("query") String query, Pageable pageRequest);

	@Query(value = "SELECT requested_user_user_id FROM user_friend_listdo WHERE userdo_user_id = :userId "
			+ "UNION "
			+ "SELECT userdo_user_id FROM user_friend_listdo WHERE requested_user_user_id = :userId",
			nativeQuery = true)
	public List<Long> findAllConnectedAndPendingUserIds(@Param("userId") Long userId);

	@Query(value = "SELECT requested_user_user_id FROM user_friend_listdo WHERE userdo_user_id = :userId AND is_accepted = true "
			+ "UNION "
			+ "SELECT userdo_user_id FROM user_friend_listdo WHERE requested_user_user_id = :userId AND is_accepted = true",
			nativeQuery = true)
	public List<Long> findAcceptedFriendUserIds(@Param("userId") Long userId);

	@Query(value = "SELECT CASE WHEN ufd.userdo_user_id IN (:candidateIds) THEN ufd.userdo_user_id ELSE ufd.requested_user_user_id END AS candidate_id, "
			+ "COUNT(DISTINCT CASE WHEN ufd.userdo_user_id IN (:candidateIds) THEN ufd.requested_user_user_id ELSE ufd.userdo_user_id END) AS mutual_count "
			+ "FROM user_friend_listdo ufd "
			+ "WHERE ufd.is_accepted = true "
			+ "AND ((ufd.userdo_user_id IN (:candidateIds) AND ufd.requested_user_user_id IN (:myFriendIds)) "
			+ "     OR (ufd.requested_user_user_id IN (:candidateIds) AND ufd.userdo_user_id IN (:myFriendIds))) "
			+ "GROUP BY candidate_id",
			nativeQuery = true)
	public List<Object[]> countMutualConnectionsBatch(@Param("candidateIds") List<Long> candidateIds, @Param("myFriendIds") List<Long> myFriendIds);

	@Query("select ufd from UserFriendListDO ufd where "
			+ "(ufd.userDO = :currentUser and ufd.requestedUser.userId in (:targetUserIds)) or "
			+ "(ufd.requestedUser = :currentUser and ufd.userDO.userId in (:targetUserIds))")
	public List<UserFriendListDO> findFriendshipsWithUsers(@Param("currentUser") UserDO currentUser, @Param("targetUserIds") List<Long> targetUserIds);
}
