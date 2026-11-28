package com.jobSifarish.notification.enums;

import lombok.Getter;

@Getter
public enum NotificationType {
    // Connections
    CONNECTION_REQUEST(NotificationCategory.CONNECTION, "New Connection Request"),
    CONNECTION_ACCEPTED(NotificationCategory.CONNECTION, "Connection Request Accepted"),

    // Messages
    DIRECT_MESSAGE(NotificationCategory.MESSAGE, "New Message Received"),

    // Live Sessions / Mentorship
    SESSION_BOOKED(NotificationCategory.SESSION, "New Session Booking Proposal"),
    SESSION_ACCEPTED(NotificationCategory.SESSION, "Session Request Accepted"),
    SESSION_REJECTED(NotificationCategory.SESSION, "Session Request Declined"),
    SESSION_CONFIRMED(NotificationCategory.SESSION, "Session Confirmed & Meeting Scheduled"),
    SESSION_CANCELLED(NotificationCategory.SESSION, "Session Cancelled"),
    SESSION_RESCHEDULED(NotificationCategory.SESSION, "Session Reschedule Proposal"),
    SESSION_COMPLETED(NotificationCategory.SESSION, "Session Completed"),
    MENTOR_VERIFIED(NotificationCategory.SESSION, "Mentor Verification Approved"),
    MENTOR_REJECTED(NotificationCategory.SESSION, "Mentor Verification Declined"),

    // Jobs
    JOB_APPLIED(NotificationCategory.JOB, "New Job Application Received"),
    JOB_STAGE_UPDATED(NotificationCategory.JOB, "Application Stage Updated"),

    // Payments & Escrow
    PAYMENT_RECEIVED(NotificationCategory.PAYMENT, "Payment Received Successfully"),
    PAYMENT_DISBURSED(NotificationCategory.PAYMENT, "Session Payout Disbursed"),
    SESSION_DISPUTED(NotificationCategory.PAYMENT, "Session Payment Disputed"),
    DISPUTE_RESOLVED(NotificationCategory.PAYMENT, "Session Dispute Resolved"),

    // Reviews & General
    NEW_REVIEW(NotificationCategory.SESSION, "New Review Received"),
    SYSTEM_ALERT(NotificationCategory.GENERAL, "Important Platform Notification");

    private final NotificationCategory category;
    private final String defaultTitle;

    NotificationType(NotificationCategory category, String defaultTitle) {
        this.category = category;
        this.defaultTitle = defaultTitle;
    }

    public static NotificationType fromSafeString(String val) {
        if (val == null || val.isBlank()) {
            return SYSTEM_ALERT;
        }
        String normalized = val.trim().toUpperCase();
        for (NotificationType type : values()) {
            if (type.name().equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        if (normalized.contains("CONNECT")) return CONNECTION_REQUEST;
        if (normalized.contains("SESSION") || normalized.contains("MEETING")) return SESSION_BOOKED;
        if (normalized.contains("JOB")) return JOB_APPLIED;
        if (normalized.contains("PAY")) return PAYMENT_RECEIVED;
        if (normalized.contains("CHAT") || normalized.contains("MSG") || normalized.contains("MESSAGE")) return DIRECT_MESSAGE;
        return SYSTEM_ALERT;
    }
}
