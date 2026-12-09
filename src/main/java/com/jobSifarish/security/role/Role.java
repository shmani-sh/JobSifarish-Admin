package com.jobSifarish.security.role;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Role {
    USER("Standard User"),
    ADMIN("System Administrator"),
    RECRUITER("Corporate Recruiter"),
    FINANCE("Finance Manager"),
    OPERATIONS("Operations Manager"),
    SUPPORT("Customer Support"),
    COMPLIANCE("Compliance & Safety Officer");

    private final String description;

    Role(String description) {
        this.description = description;
    }

    @JsonValue
    public String getValue() {
        return this.name();
    }

    public String getDescription() {
        return description;
    }

    /**
     * Authority representation required by Spring Security hasRole(...) conventions.
     * hasRole("ADMIN") verifies the GrantedAuthority "ROLE_ADMIN".
     */
    public String getAuthority() {
        return "ROLE_" + this.name();
    }

    public boolean isAdmin() {
        return this == ADMIN;
    }

    public boolean isUser() {
        return this == USER;
    }

    public boolean isRecruiter() {
        return this == RECRUITER;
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

    /**
     * Case-insensitive factory method that parses role strings,
     * cleanly tolerating any legacy "ROLE_" prefix if passed.
     * Examples: "USER", "ROLE_USER", "admin", "ROLE_ADMIN", "finance", "operations", "support", "compliance".
     */
    @JsonCreator
    public static Role fromString(String roleStr) {
        if (roleStr == null || roleStr.trim().isEmpty()) {
            return USER;
        }
        String normalized = roleStr.trim().toUpperCase();
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring(5);
        }

        for (Role r : values()) {
            if (r.name().equalsIgnoreCase(normalized)) {
                return r;
            }
        }

        throw new IllegalArgumentException(
                "Invalid user role: '" + roleStr + "'. Allowed roles: USER, ADMIN, RECRUITER, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE");
    }

    /**
     * Safe validator checking if a role string can be mapped to a valid Role enum.
     */
    public static boolean isValidRole(String roleStr) {
        if (roleStr == null || roleStr.trim().isEmpty()) {
            return false;
        }
        try {
            fromString(roleStr);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
