package com.jobSifarish.security;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.exception.ForbiddenException;
import com.jobSifarish.security.role.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/**
 * Resolves the staff member performing the current request from {@code public.admin_user_model}.
 * Never falls back to a placeholder identity: if there is no authenticated staff member,
 * the action is refused, so every audit entry names a real employee.
 */
@Component
@RequiredArgsConstructor
public class CurrentAdmin {

    private final UserAuthContext userAuthContext;

    public AdminUserModel get() {
        AdminUserModel admin = userAuthContext.getAuthenticatedAdmin();
        if (!isStaff(admin.getRole())) {
            throw new ForbiddenException("Only authorized staff members can perform this action");
        }
        return admin;
    }

    public AdminActor actor() {
        return AdminActor.from(get());
    }

    public boolean isAdmin() {
        return get().getRole() == AdminRole.ADMIN;
    }

    public boolean isFinance() {
        return get().getRole() == AdminRole.FINANCE;
    }

    public boolean isOperations() {
        return get().getRole() == AdminRole.OPERATIONS;
    }

    public boolean isSupport() {
        return get().getRole() == AdminRole.SUPPORT;
    }

    public boolean isCompliance() {
        return get().getRole() == AdminRole.COMPLIANCE;
    }

    public static boolean isStaff(AdminRole role) {
        return role == AdminRole.ADMIN
                || role == AdminRole.FINANCE
                || role == AdminRole.OPERATIONS
                || role == AdminRole.SUPPORT
                || role == AdminRole.COMPLIANCE;
    }

    public static boolean isStaff(Role role) {
        return role == Role.ADMIN
                || role == Role.FINANCE
                || role == Role.OPERATIONS
                || role == Role.SUPPORT
                || role == Role.COMPLIANCE;
    }

    public static boolean isStaff(UserDetails details) {
        for (GrantedAuthority authority : details.getAuthorities()) {
            String name = authority.getAuthority();
            for (AdminRole adminRole : AdminRole.values()) {
                if (adminRole.getAuthority().equals(name)) {
                    return true;
                }
            }
        }
        return false;
    }
}
