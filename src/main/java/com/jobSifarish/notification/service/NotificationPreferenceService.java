package com.jobSifarish.notification.service;

import com.jobSifarish.notification.dto.NotificationPreferenceDTO;
import com.jobSifarish.notification.dto.UpdateNotificationPreferenceRequest;
import com.jobSifarish.notification.entity.UserNotificationPreferenceDO;
import com.jobSifarish.notification.enums.NotificationCategory;
import com.jobSifarish.notification.enums.NotificationChannel;

public interface NotificationPreferenceService {

    NotificationPreferenceDTO getPreferences(Long userId);

    NotificationPreferenceDTO updatePreferences(Long userId, UpdateNotificationPreferenceRequest request);

    boolean isNotificationAllowed(Long userId, NotificationCategory category, NotificationChannel channel);

    UserNotificationPreferenceDO getOrCreatePreferenceDO(Long userId);
}
