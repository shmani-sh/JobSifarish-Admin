package com.jobSifarish.notification.event;

import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    public void publish(NotificationEvent event) {
        if (event == null || event.getReceiver() == null) {
            log.warn("Skipping notification event publish: event or receiver is null");
            return;
        }
        log.info("Publishing async notification event: type={}, receiverId={}, typeId={}",
                event.getType(), event.getReceiver().getUserId(), event.getTypeId());
        applicationEventPublisher.publishEvent(event);
    }

    public void publish(UserDO sender, UserDO receiver, NotificationType type, Long typeId, String title, String message, String actionUrl, Map<String, Object> metadata) {
        // The listener runs asynchronously after commit, outside this persistence context:
        // materialise lazy proxies now so it can read name/email without a LazyInitializationException.
        NotificationEvent event = NotificationEvent.builder()
                .sender(sender == null ? null : (UserDO) org.hibernate.Hibernate.unproxy(sender))
                .receiver(receiver == null ? null : (UserDO) org.hibernate.Hibernate.unproxy(receiver))
                .type(type)
                .typeId(typeId)
                .title(title)
                .message(message)
                .actionUrl(actionUrl)
                .metadata(metadata)
                .build();
        publish(event);
    }

    public void publish(UserDO sender, UserDO receiver, NotificationType type, Long typeId, String message, String actionUrl) {
        publish(sender, receiver, type, typeId, type != null ? type.getDefaultTitle() : null, message, actionUrl, null);
    }

    public void publish(UserDO sender, UserDO receiver, NotificationType type, Long typeId, String message) {
        publish(sender, receiver, type, typeId, type != null ? type.getDefaultTitle() : null, message, null, null);
    }
}
