package com.jobSifarish.admin.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Roles allowed in {@code public.admin_user_model}.
 * Platform customer accounts ({@code USER}, {@code RECRUITER}) live in {@code public.userdo}.
 */
public enum AdminRole {
    ADMIN("System Administrator"),
    FINANCE("Finance Manager"),
    OPERATIONS("Operations Manager"),
    SUPPORT("Customer Support"),
    COMPLIANCE("Compliance & Safety Officer");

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

    public boolean isFinance() {
        return this == FINANCE;
    }

    public boolean isOperations() {
        return this == OPERATIONS;
    }

    public boolean isSupport() {
        return this == SUPPORT;
    }

    public boolean isCompliance() {
        return this == COMPLIANCE;
    }

    @JsonCreator
    public static AdminRole fromString(String roleStr) {
        if (roleStr == null || roleStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Admin role is required (ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE)");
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
        throw new IllegalArgumentException(
                "Invalid admin role: '" + roleStr + "'. Allowed roles: ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE");
    }
}
