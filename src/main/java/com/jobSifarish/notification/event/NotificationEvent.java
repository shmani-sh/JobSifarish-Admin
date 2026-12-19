package com.jobSifarish.notification.event;

import com.jobSifarish.notification.enums.NotificationCategory;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.CommonUtils;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;

@Getter
@Builder
@ToString(exclude = {"sender", "receiver"})
public class NotificationEvent implements Serializable {

    private final UserDO sender;
    private final UserDO receiver;
    private final NotificationType type;
    private final Long typeId;
    private final String title;
    private final String message;
    private final String actionUrl;
    private final Map<String, Object> metadata;

    @Builder.Default
    private final boolean skipInApp = false;

    /** True when the caller already sent its own dedicated e-mail: no general notification e-mail then. */
    @Builder.Default
    private final boolean skipEmail = false;

    @Builder.Default
    private final long timestamp = CommonUtils.getCurrentLongTime();

    public NotificationCategory getCategory() {
        return type != null ? type.getCategory() : NotificationCategory.GENERAL;
    }

    public String getResolvedTitle() {
        if (title != null && !title.isBlank()) {
            return title;
        }
        return type != null ? type.getDefaultTitle() : "Notification Alert";
    }

    public Map<String, Object> getSafeMetadata() {
        return metadata != null ? metadata : Collections.emptyMap();
    }
}
