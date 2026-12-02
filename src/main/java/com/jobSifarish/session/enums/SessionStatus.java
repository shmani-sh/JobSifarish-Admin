package com.jobSifarish.session.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum SessionStatus {
    REQUESTED,
    ACCEPTED,
    REJECTED,
    CONFIRMED,
    RESCHEDULE_REQUESTED,
    COMPLETED,
    CANCELLED,
    EXPIRED;

    @JsonValue
    public String getValue() {
        return this.name();
    }

    /**
     * Case-insensitive parser supporting status names and common action verbs
     * (e.g. "ACCEPT" -> ACCEPTED, "REJECT" -> REJECTED, "CANCEL" -> CANCELLED, "COMPLETE" -> COMPLETED, "EXPIRE" -> EXPIRED).
     */
    @JsonCreator
    public static SessionStatus fromString(String statusStr) {
        if (statusStr == null || statusStr.trim().isEmpty()) {
            return null;
        }
        String normalized = statusStr.trim().toUpperCase();

        // Direct name match
        for (SessionStatus s : values()) {
            if (s.name().equalsIgnoreCase(normalized)) {
                return s;
            }
        }

        // Action verb normalization
        return switch (normalized) {
            case "ACCEPT" -> ACCEPTED;
            case "REJECT" -> REJECTED;
            case "CANCEL" -> CANCELLED;
            case "COMPLETE" -> COMPLETED;
            case "CONFIRM" -> CONFIRMED;
            case "REQUEST" -> REQUESTED;
            case "EXPIRE" -> EXPIRED;
            case "RESCHEDULE", "RESCHEDULE_REQUEST" -> RESCHEDULE_REQUESTED;
            default -> throw new IllegalArgumentException(
                    "Invalid session status: '" + statusStr + "'. Allowed values: REQUESTED, ACCEPTED, REJECTED, CONFIRMED, RESCHEDULE_REQUESTED, COMPLETED, CANCELLED, EXPIRED"
            );
        };
    }
}
