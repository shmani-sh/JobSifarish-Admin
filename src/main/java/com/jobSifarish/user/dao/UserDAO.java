package com.jobSifarish.user.dao;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Admin-side access to the shared user table. Only the queries the admin service needs are kept here;
 * user-app search/suggestion queries live in the user application.
 */
@Repository
public interface UserDAO extends JpaRepository<UserDO, Long>, JpaSpecificationExecutor<UserDO> {

    long countByMentorVerifiedTrue();

    @Query("select count(u) from UserDO u where u.isUserBlocked = true")
    long countBlockedUsers();

    @Query("select count(u) from UserDO u where u.isDeleted = true")
    long countDeletedUsers();

    @Query("select count(u) from UserDO u where u.userRole = :role and u.isUserBlocked = false and u.isDeleted = false")
    long countActiveByRole(@Param("role") Role role);

    @Query("select u from UserDO u where lower(u.emailAddress) = lower(?1)")
    UserDO findByEmailAddress(String emailAddress);

    @Query("select u from UserDO u where lower(u.emailAddress) = lower(?1) and u.isEmailVerified = true")
    UserDO findByEmailAddressVerified(String emailAddress);

    Page<UserDO> findByPendingDuesAmountGreaterThanOrderByPendingDuesAmountDesc(double minDues, Pageable pageable);

    @Query("select count(u) from UserDO u where u.pendingDuesAmount > 0")
    long countUsersWithPendingDues();

    @Query("select coalesce(sum(u.pendingDuesAmount), 0) from UserDO u where u.pendingDuesAmount > 0")
    Double sumPendingDues();
}
