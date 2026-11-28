package com.jobSifarish.notification.event;

import com.jobSifarish.notification.dao.NotificationDAO;
import com.jobSifarish.notification.dto.NotificationItemDTO;
import com.jobSifarish.notification.entity.NotificationDO;
import com.jobSifarish.notification.enums.NotificationCategory;
import com.jobSifarish.notification.enums.NotificationChannel;
import com.jobSifarish.notification.service.NotificationPreferenceService;
import com.jobSifarish.notification.util.NotificationEmailTemplate;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.CommonUtils;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private final NotificationDAO notificationDAO;
    private final NotificationPreferenceService preferenceService;

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    @Autowired(required = false)
    private JavaMailSender emailSender;

    @Value("${mail_reply_email:noreply.jobsifarish@gmail.com}")
    private String replyFromMail;

    @Async("mailTaskExecutor")
    @EventListener
    public void handleNotificationEvent(NotificationEvent event) {
        if (event == null || event.getReceiver() == null) {
            log.warn("Discarding null event or event without receiver");
            return;
        }

        UserDO receiver = event.getReceiver();
        UserDO sender = event.getSender();
        Long receiverId = receiver.getUserId();
        NotificationCategory category = event.getCategory();

        log.debug("Processing notification event: type={}, receiverId={}, category={}",
                event.getType(), receiverId, category);

        // 1. Process In-App & WebSocket Channel
        if (!event.isSkipInApp() && preferenceService.isNotificationAllowed(receiverId, category, NotificationChannel.IN_APP)) {
            deliverInAppNotification(event, sender, receiver);
        } else if (!event.isSkipInApp()) {
            log.info("In-App notification skipped for userId={} due to user preference (category={})",
                    receiverId, category);
        }

        // 2. Process Email Channel
        if (preferenceService.isNotificationAllowed(receiverId, category, NotificationChannel.EMAIL)) {
            deliverEmailNotification(event, receiver);
        } else {
            log.info("Email notification skipped for userId={} due to user preference (category={})",
                    receiverId, category);
        }

        // 3. Process Push Channel
        if (preferenceService.isNotificationAllowed(receiverId, category, NotificationChannel.PUSH)) {
            deliverPushNotification(event, receiver);
        }
    }

    private void deliverInAppNotification(NotificationEvent event, UserDO sender, UserDO receiver) {
        try {
            long now = CommonUtils.getCurrentLongTime();
            String typeStr = event.getType() != null ? event.getType().name() : "GENERAL";

            NotificationDO entity = NotificationDO.builder()
                    .notificationSenderId(sender != null ? sender.getUserId() : null)
                    .notificationRecieverId(receiver.getUserId())
                    .notificationType(typeStr)
                    .notificationTypeId(event.getTypeId())
                    .message(event.getMessage())
                    .createTime(now)
                    .isNotificationRead(false)
                    .build();

            NotificationDO saved = notificationDAO.save(entity);
            NotificationItemDTO dto = NotificationItemDTO.fromEntity(saved, sender);

            if (messagingTemplate != null && receiver.getEmailAddress() != null) {
                try {
                    messagingTemplate.convertAndSendToUser(receiver.getEmailAddress(), "/queue/notifications", dto);
                    log.info("Pushed WebSocket notification [{}] to user {}", typeStr, receiver.getEmailAddress());
                } catch (Exception wsEx) {
                    log.warn("Failed to push WebSocket notification to {}: {}", receiver.getEmailAddress(), wsEx.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("Failed to deliver in-app notification to userId {}: {}", receiver.getUserId(), e.getMessage(), e);
        }
    }

    private void deliverEmailNotification(NotificationEvent event, UserDO receiver) {
        if (emailSender == null) {
            log.debug("JavaMailSender is not configured; skipping email dispatch");
            return;
        }

        String recipientEmail = receiver.getEmailAddress();
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.warn("Cannot send email: receiver userId {} has no email address", receiver.getUserId());
            return;
        }

        try {
            String recipientName = receiver.getFullName() != null ? receiver.getFullName() : "Member";
            String title = event.getResolvedTitle();
            String htmlContent = NotificationEmailTemplate.buildEmail(
                    recipientName,
                    title,
                    event.getMessage(),
                    event.getActionUrl(),
                    event.getSafeMetadata()
            );

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(replyFromMail);
            helper.setTo(recipientEmail);
            helper.setSubject(title + " - JobSifarish");
            helper.setText(htmlContent, true);

            emailSender.send(message);
            log.info("Notification email [{}] successfully sent to {}", title, recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send notification email to {}: {}", recipientEmail, e.getMessage());
        }
    }

    private void deliverPushNotification(NotificationEvent event, UserDO receiver) {
        // Push notification dispatcher hook (FCM / APNs)
        log.debug("Push notification ready for delivery to userId {}: title={}",
                receiver.getUserId(), event.getResolvedTitle());
    }
}
