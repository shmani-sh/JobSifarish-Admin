package com.jobSifarish.notification.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_notification_preferences", indexes = {
        @Index(name = "idx_user_pref_user_id", columnList = "userId", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserNotificationPreferenceDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    // Delivery Channels
    @Builder.Default
    @Column(nullable = false)
    private Boolean emailNotifications = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean inAppNotifications = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean pushNotifications = true;

    // Feature Categories
    @Builder.Default
    @Column(nullable = false)
    private Boolean connectionAlerts = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean sessionAlerts = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean jobAlerts = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean paymentAlerts = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean messageAlerts = true;

    private Long createTime;
    private Long updateTime;
}
