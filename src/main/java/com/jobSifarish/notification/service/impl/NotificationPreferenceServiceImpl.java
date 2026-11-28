package com.jobSifarish.notification.service.impl;

import com.jobSifarish.notification.dao.UserNotificationPreferenceDAO;
import com.jobSifarish.notification.dto.NotificationPreferenceDTO;
import com.jobSifarish.notification.dto.UpdateNotificationPreferenceRequest;
import com.jobSifarish.notification.entity.UserNotificationPreferenceDO;
import com.jobSifarish.notification.enums.NotificationCategory;
import com.jobSifarish.notification.enums.NotificationChannel;
import com.jobSifarish.notification.service.NotificationPreferenceService;
import com.jobSifarish.util.CommonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationPreferenceServiceImpl implements NotificationPreferenceService {

    private final UserNotificationPreferenceDAO preferenceDAO;

    @Override
    @Transactional(readOnly = true)
    public NotificationPreferenceDTO getPreferences(Long userId) {
        if (userId == null) {
            return NotificationPreferenceDTO.fromEntity(null);
        }
        UserNotificationPreferenceDO pref = preferenceDAO.findByUserId(userId)
                .orElse(null);
        return NotificationPreferenceDTO.fromEntity(pref);
    }

    @Override
    @Transactional
    public NotificationPreferenceDTO updatePreferences(Long userId, UpdateNotificationPreferenceRequest request) {
        if (userId == null) {
            return NotificationPreferenceDTO.fromEntity(null);
        }

        UserNotificationPreferenceDO pref = getOrCreatePreferenceDO(userId);
        long now = CommonUtils.getCurrentLongTime();

        if (request != null) {
            if (request.getEmailNotifications() != null) {
                pref.setEmailNotifications(request.getEmailNotifications());
            }
            if (request.getInAppNotifications() != null) {
                pref.setInAppNotifications(request.getInAppNotifications());
            }
            if (request.getPushNotifications() != null) {
                pref.setPushNotifications(request.getPushNotifications());
            }
            if (request.getConnectionAlerts() != null) {
                pref.setConnectionAlerts(request.getConnectionAlerts());
            }
            if (request.getSessionAlerts() != null) {
                pref.setSessionAlerts(request.getSessionAlerts());
            }
            if (request.getJobAlerts() != null) {
                pref.setJobAlerts(request.getJobAlerts());
            }
            if (request.getPaymentAlerts() != null) {
                pref.setPaymentAlerts(request.getPaymentAlerts());
            }
            if (request.getMessageAlerts() != null) {
                pref.setMessageAlerts(request.getMessageAlerts());
            }
        }

        pref.setUpdateTime(now);
        UserNotificationPreferenceDO saved = preferenceDAO.save(pref);
        log.info("Updated notification preferences for userId: {}", userId);
        return NotificationPreferenceDTO.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isNotificationAllowed(Long userId, NotificationCategory category, NotificationChannel channel) {
        if (userId == null || channel == null) {
            return false;
        }

        UserNotificationPreferenceDO pref = preferenceDAO.findByUserId(userId).orElse(null);
        if (pref == null) {
            // Default: all enabled
            return true;
        }

        // 1. Channel master switch
        switch (channel) {
            case IN_APP:
                if (!Boolean.TRUE.equals(pref.getInAppNotifications())) return false;
                break;
            case EMAIL:
                if (!Boolean.TRUE.equals(pref.getEmailNotifications())) return false;
                break;
            case PUSH:
                if (!Boolean.TRUE.equals(pref.getPushNotifications())) return false;
                break;
        }

        // 2. Category level check
        if (category == null) {
            return true;
        }

        switch (category) {
            case CONNECTION:
                return Boolean.TRUE.equals(pref.getConnectionAlerts());
            case SESSION:
                return Boolean.TRUE.equals(pref.getSessionAlerts());
            case JOB:
                return Boolean.TRUE.equals(pref.getJobAlerts());
            case PAYMENT:
                return Boolean.TRUE.equals(pref.getPaymentAlerts());
            case MESSAGE:
                return Boolean.TRUE.equals(pref.getMessageAlerts());
            case GENERAL:
            default:
                return true;
        }
    }

    @Override
    @Transactional
    public UserNotificationPreferenceDO getOrCreatePreferenceDO(Long userId) {
        return preferenceDAO.findByUserId(userId)
                .orElseGet(() -> {
                    long now = CommonUtils.getCurrentLongTime();
                    UserNotificationPreferenceDO newPref = UserNotificationPreferenceDO.builder()
                            .userId(userId)
                            .emailNotifications(true)
                            .inAppNotifications(true)
                            .pushNotifications(true)
                            .connectionAlerts(true)
                            .sessionAlerts(true)
                            .jobAlerts(true)
                            .paymentAlerts(true)
                            .messageAlerts(true)
                            .createTime(now)
                            .updateTime(now)
                            .build();
                    return preferenceDAO.save(newPref);
                });
    }
}
