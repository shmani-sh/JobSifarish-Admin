package com.jobSifarish.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Request model to update user notification preferences (any omitted field retains its current value)")
public class UpdateNotificationPreferenceRequest {

    // Channels
    @Schema(description = "Enable or disable email delivery", example = "true")
    private Boolean emailNotifications;

    @Schema(description = "Enable or disable in-app and WebSocket notifications", example = "true")
    private Boolean inAppNotifications;

    @Schema(description = "Enable or disable push notifications", example = "true")
    private Boolean pushNotifications;

    // Categories
    @Schema(description = "Enable or disable connection alerts", example = "true")
    private Boolean connectionAlerts;

    @Schema(description = "Enable or disable session and mentorship alerts", example = "true")
    private Boolean sessionAlerts;

    @Schema(description = "Enable or disable job application alerts", example = "true")
    private Boolean jobAlerts;

    @Schema(description = "Enable or disable payment and payout alerts", example = "true")
    private Boolean paymentAlerts;

    @Schema(description = "Enable or disable direct message alerts", example = "true")
    private Boolean messageAlerts;
}
