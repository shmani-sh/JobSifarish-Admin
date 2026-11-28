package com.jobSifarish.notification.dao;

import com.jobSifarish.notification.entity.UserNotificationPreferenceDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserNotificationPreferenceDAO extends JpaRepository<UserNotificationPreferenceDO, Long> {

    Optional<UserNotificationPreferenceDO> findByUserId(Long userId);
}
