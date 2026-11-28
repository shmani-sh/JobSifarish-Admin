package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserBlockDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserBlockDAO extends JpaRepository<UserBlockDO, Long> {

    Optional<UserBlockDO> findByBlockerAndBlockedUser(UserDO blocker, UserDO blockedUser);

    boolean existsByBlockerAndBlockedUser(UserDO blocker, UserDO blockedUser);

    @Query("SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END FROM UserBlockDO b " +
           "WHERE (b.blocker = :user1 AND b.blockedUser = :user2) " +
           "   OR (b.blocker = :user2 AND b.blockedUser = :user1)")
    boolean areUsersMutuallyBlocked(@Param("user1") UserDO user1, @Param("user2") UserDO user2);

    @Query(value = "SELECT blocked_user_id FROM user_block_list WHERE blocker_user_id = :userId " +
                   "UNION " +
                   "SELECT blocker_user_id FROM user_block_list WHERE blocked_user_id = :userId",
           nativeQuery = true)
    List<Long> findAllBlockedAndBlockerUserIds(@Param("userId") Long userId);

    @Query(value = "SELECT b FROM UserBlockDO b JOIN FETCH b.blockedUser WHERE b.blocker = :blocker ORDER BY b.createdAt DESC",
           countQuery = "SELECT COUNT(b) FROM UserBlockDO b WHERE b.blocker = :blocker")
    Page<UserBlockDO> findByBlockerWithBlockedUser(@Param("blocker") UserDO blocker, Pageable pageable);
}
