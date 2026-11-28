package com.jobSifarish.notification.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.notification.dao.NotificationDAO;
import com.jobSifarish.notification.dto.NotificationItemDTO;
import com.jobSifarish.notification.dto.UnreadCountDTO;
import com.jobSifarish.notification.entity.NotificationDO;
import com.jobSifarish.notification.enums.NotificationChannel;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEvent;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.notification.service.NotificationPreferenceService;
import com.jobSifarish.notification.service.NotificationService;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.CommonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final UserAuthContext userAuthContext;
    private final NotificationDAO notificationDAO;
    private final MessageDAO messageDAO;
    private final NotificationPreferenceService preferenceService;
    private final NotificationEventPublisher eventPublisher;

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<NotificationItemDTO>>> getNotifications(int pageNo, int noOfRecords) {
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long userId = user.getUserId();

        // 1. Minimum pageNo is 1 (as requested by user)
        int targetPage = Math.max(1, pageNo);
        int targetRecords = Math.max(1, Math.min(100, noOfRecords));

        // 2. Internally pageNo gets decreased by one (0-based indexing for PageRequest)
        int internalPageIndex = targetPage - 1;

        Pageable pageable = PageRequest.of(internalPageIndex, targetRecords);
        Page<Object[]> notificationPage = notificationDAO.findNotificationsByReceiverId(userId, pageable);

        List<NotificationItemDTO> items = new ArrayList<>();
        if (notificationPage != null && notificationPage.hasContent()) {
            Map<String, String> s3UrlCache = new HashMap<>();

            for (Object[] row : notificationPage.getContent()) {
                NotificationItemDTO dto = NotificationItemDTO.fromRow(row);
                if (dto != null) {
                    if (dto.getSender() != null) {
                        dto.getSender().setProfileImageUrl(resolveMediaUrl(dto.getSender().getProfileImageUrl(), s3UrlCache));
                        dto.getSender().setCoverImageUrl(resolveMediaUrl(dto.getSender().getCoverImageUrl(), s3UrlCache));
                    }
                    items.add(dto);
                }
            }
        }

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(targetPage)
                .noOfRecords(targetRecords)
                .totalPages(notificationPage != null ? notificationPage.getTotalPages() : 0)
                .totalRecords(notificationPage != null ? notificationPage.getTotalElements() : 0L)
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Notification Details fetched succesfully", items, pageMeta));
    }

    private String resolveMediaUrl(String rawPath, Map<String, String> cache) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }
        if (rawPath.startsWith("http://") || rawPath.startsWith("https://")) {
            return rawPath;
        }
        return cache.computeIfAbsent(rawPath, path -> {
            try {
                return AWSS3Utils.getS3DownloadUrl(path);
            } catch (Exception e) {
                log.debug("Could not resolve S3 URL for path {}: {}", path, e.getMessage());
                return path;
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<UnreadCountDTO>> getTopHeaderUnReadCount() {
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long userId = user.getUserId();

        int unreadNotificationCount = notificationDAO.getUnReadNotificationCount(userId);
        int unreadMessageCount = 0;
        try {
            unreadMessageCount = messageDAO.getUnReadMessageCount(user);
        } catch (Exception e) {
            log.warn("Error calculating unread message count for user {}: {}", userId, e.getMessage());
        }

        UnreadCountDTO counts = UnreadCountDTO.of(unreadNotificationCount, unreadMessageCount);

        return ResponseEntity.ok(ApiResponse.success(200, "Details fetched succesfully", counts));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> readNotification(String notificationId) {
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long userId = user.getUserId();

        Long numericId = com.jobSifarish.util.HashIdUtil.decodeOrParse(notificationId);

        if (numericId != null) {
            notificationDAO.readNotificationById(numericId, userId);
            log.info("Marked single notification {} (hashId: {}) as read for user {}", numericId, notificationId, userId);
            return ResponseEntity.ok(ApiResponse.success(200, "Notification marked as read successfully", null));
        } else {
            notificationDAO.readAllNotification(userId);
            log.info("Marked all unread notifications as read for user {}", userId);
            return ResponseEntity.ok(ApiResponse.success(200, "All notifications marked as read successfully", null));
        }
    }

    @Override
    @Transactional
    public NotificationItemDTO createAndSendNotification(UserDO sender, UserDO receiver, String notificationType, Long typeId, String message) {
        if (receiver == null) return null;

        NotificationType resolvedType = NotificationType.fromSafeString(notificationType);
        NotificationItemDTO dto = null;

        // 1. In-App Notification Delivery (if enabled by recipient's preferences)
        if (preferenceService.isNotificationAllowed(receiver.getUserId(), resolvedType.getCategory(), NotificationChannel.IN_APP)) {
            long now = CommonUtils.getCurrentLongTime();
            String storedType = (notificationType != null && !notificationType.isBlank())
                    ? notificationType
                    : resolvedType.name();

            NotificationDO notification = NotificationDO.builder()
                    .notificationSenderId(sender != null ? sender.getUserId() : null)
                    .notificationRecieverId(receiver.getUserId())
                    .notificationType(storedType)
                    .notificationTypeId(typeId)
                    .message(message)
                    .createTime(now)
                    .isNotificationRead(false)
                    .build();

            NotificationDO saved = notificationDAO.save(notification);
            dto = NotificationItemDTO.fromEntity(saved, sender);

            if (messagingTemplate != null && receiver.getEmailAddress() != null) {
                try {
                    messagingTemplate.convertAndSendToUser(receiver.getEmailAddress(), "/queue/notifications", dto);
                    log.info("Dispatched unified WebSocket notification [{}] to user {}", storedType, receiver.getEmailAddress());
                } catch (Exception e) {
                    log.warn("Failed to push WebSocket notification to {}: {}", receiver.getEmailAddress(), e.getMessage());
                }
            }
        } else {
            log.info("In-App notification skipped for userId={} due to user preferences (category={})",
                    receiver.getUserId(), resolvedType.getCategory());
        }

        // 2. Email Notification Dispatch via async event listener (skip in-app since already processed above)
        if (preferenceService.isNotificationAllowed(receiver.getUserId(), resolvedType.getCategory(), NotificationChannel.EMAIL)) {
            try {
                NotificationEvent emailEvent = NotificationEvent.builder()
                        .sender(sender)
                        .receiver(receiver)
                        .type(resolvedType)
                        .typeId(typeId)
                        .message(message)
                        .skipInApp(true)
                        .build();
                eventPublisher.publish(emailEvent);
            } catch (Exception ex) {
                log.warn("Failed to publish email notification event: {}", ex.getMessage());
            }
        }

        return dto;
    }
}
