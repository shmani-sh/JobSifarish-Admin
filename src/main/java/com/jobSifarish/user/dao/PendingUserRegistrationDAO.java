package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.PendingUserRegistrationDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface PendingUserRegistrationDAO extends JpaRepository<PendingUserRegistrationDO, Long> {

    Optional<PendingUserRegistrationDO> findByEmailAddress(String emailAddress);

    @Transactional
    @Modifying
    void deleteByEmailAddress(String emailAddress);

    @Transactional
    @Modifying
    void deleteByCreatedAtBefore(LocalDateTime expiryTime);
}
