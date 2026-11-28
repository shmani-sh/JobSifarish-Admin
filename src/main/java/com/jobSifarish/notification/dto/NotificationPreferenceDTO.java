package com.jobSifarish.notification.dto;

import com.jobSifarish.notification.entity.UserNotificationPreferenceDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "User Notification Preferences response model")
public class NotificationPreferenceDTO {

    // Channels
    @Schema(description = "Deliver alerts via Email", example = "true")
    private Boolean emailNotifications;

    @Schema(description = "Deliver alerts in-app & via live WebSockets", example = "true")
    private Boolean inAppNotifications;

    @Schema(description = "Deliver alerts via Mobile Push", example = "true")
    private Boolean pushNotifications;

    // Categories
    @Schema(description = "Alerts for new connection requests & acceptances", example = "true")
    private Boolean connectionAlerts;

    @Schema(description = "Alerts for live session bookings, updates & reschedules", example = "true")
    private Boolean sessionAlerts;

    @Schema(description = "Alerts for job postings, applications & stage updates", example = "true")
    private Boolean jobAlerts;

    @Schema(description = "Alerts for payouts, payments, and disputes", example = "true")
    private Boolean paymentAlerts;

    @Schema(description = "Alerts for new direct messages", example = "true")
    private Boolean messageAlerts;

    public static NotificationPreferenceDTO fromEntity(UserNotificationPreferenceDO entity) {
        if (entity == null) {
            return NotificationPreferenceDTO.builder()
                    .emailNotifications(true)
                    .inAppNotifications(true)
                    .pushNotifications(true)
                    .connectionAlerts(true)
                    .sessionAlerts(true)
                    .jobAlerts(true)
                    .paymentAlerts(true)
                    .messageAlerts(true)
                    .build();
        }

        return NotificationPreferenceDTO.builder()
                .emailNotifications(Boolean.TRUE.equals(entity.getEmailNotifications()))
                .inAppNotifications(Boolean.TRUE.equals(entity.getInAppNotifications()))
                .pushNotifications(Boolean.TRUE.equals(entity.getPushNotifications()))
                .connectionAlerts(Boolean.TRUE.equals(entity.getConnectionAlerts()))
                .sessionAlerts(Boolean.TRUE.equals(entity.getSessionAlerts()))
                .jobAlerts(Boolean.TRUE.equals(entity.getJobAlerts()))
                .paymentAlerts(Boolean.TRUE.equals(entity.getPaymentAlerts()))
                .messageAlerts(Boolean.TRUE.equals(entity.getMessageAlerts()))
                .build();
    }
}
