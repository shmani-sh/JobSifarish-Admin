package com.jobSifarish.admin.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Roles allowed in {@code public.admin_user_model}.
 * Platform customer accounts ({@code USER}, {@code RECRUITER}) live in {@code public.userdo}.
 */
public enum AdminRole {
    ADMIN("System Administrator"),
    MODERATOR("Content Moderator"),
    FINANCE("Finance Manager");

    private final String description;

    AdminRole(String description) {
        this.description = description;
    }

    @JsonValue
    public String getValue() {
        return this.name();
    }

    public String getDescription() {
        return description;
    }

    public String getAuthority() {
        return "ROLE_" + this.name();
    }

    public boolean isAdmin() {
        return this == ADMIN;
    }

    public boolean isModerator() {
        return this == MODERATOR;
    }

    public boolean isFinance() {
        return this == FINANCE;
    }

    @JsonCreator
    public static AdminRole fromString(String roleStr) {
        if (roleStr == null || roleStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Admin role is required (ADMIN, MODERATOR or FINANCE)");
        }
        String normalized = roleStr.trim().toUpperCase();
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring(5);
        }
        for (AdminRole r : values()) {
            if (r.name().equalsIgnoreCase(normalized)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Invalid admin role: '" + roleStr + "'. Allowed roles: ADMIN, MODERATOR, FINANCE");
    }
}
