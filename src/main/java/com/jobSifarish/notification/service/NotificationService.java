package com.jobSifarish.notification.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.notification.dto.NotificationItemDTO;
import com.jobSifarish.notification.dto.UnreadCountDTO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface NotificationService {

    ResponseEntity<ApiResponse<List<NotificationItemDTO>>> getNotifications(int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<UnreadCountDTO>> getTopHeaderUnReadCount();

    ResponseEntity<ApiResponse<Void>> readNotification(String notificationId);

    NotificationItemDTO createAndSendNotification(UserDO sender, UserDO receiver, String notificationType, Long typeId, String message);
}
