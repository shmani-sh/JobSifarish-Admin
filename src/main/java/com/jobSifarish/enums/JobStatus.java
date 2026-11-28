package com.jobSifarish.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Status lifecycle of a job posting on JobSifarish.
 */
@Schema(description = "Job posting lifecycle status", enumAsRef = true)
public enum JobStatus {
    ACTIVE("Active / Accepting Applications"),
    CLOSED("Closed / Applications Paused"),
    ARCHIVED("Archived / Historical Opening"),
    DELETED("Soft-Deleted / Hidden");

    private final String description;

    JobStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonValue
    public String getValue() {
        return this.name();
    }

    /**
     * Robust case-insensitive JSON creator supporting enum names and action aliases
     * (e.g. "active", "open", "reopen" -> ACTIVE; "close", "closed" -> CLOSED).
     */
    @JsonCreator
    public static JobStatus fromString(String val) {
        if (val == null || val.trim().isEmpty()) {
            return null;
        }
        String normalized = val.trim().toUpperCase();

        for (JobStatus status : values()) {
            if (status.name().equalsIgnoreCase(normalized)) {
                return status;
            }
        }

        return switch (normalized) {
            case "OPEN", "REOPEN" -> ACTIVE;
            case "CLOSE" -> CLOSED;
            case "ARCHIVE" -> ARCHIVED;
            case "DELETE", "REMOVE" -> DELETED;
            default -> throw new IllegalArgumentException(
                    "Invalid JobStatus: '" + val + "'. Allowed values: ACTIVE, CLOSED, ARCHIVED, DELETED"
            );
        };
    }
}
