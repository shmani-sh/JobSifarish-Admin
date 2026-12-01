package com.jobSifarish.specification.criteria;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;

import java.util.Arrays;
import java.util.Locale;

/** Filters for the platform user directory. */
public record UserCriteria(String keyword, Role role, AccountState state, Boolean mentorVerified, Boolean emailVerified) {

    /** Account state filter of the user directory. */
    public enum AccountState {
        ALL, ACTIVE, BLOCKED, REPORTED, DELETED;

        public static AccountState parse(String value) {
            if (value == null || value.isBlank()) return ALL;
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw BusinessException.badRequest("Invalid status '" + value + "'. Allowed: " + Arrays.toString(values()));
            }
        }
    }

    public UserCriteria {
        keyword = CriteriaValues.text(keyword);
        state = state == null ? AccountState.ALL : state;
    }
}
