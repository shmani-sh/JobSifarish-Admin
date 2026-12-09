package com.jobSifarish.security;

import com.jobSifarish.admin.entity.AdminUserModel;

/**
 * Identity of the internal staff member from {@code admin_user_model} performing an admin action.
 */
public record AdminActor(Long adminId, String email, String role) {

    public static AdminActor from(AdminUserModel admin) {
        if (admin == null) {
            return null;
        }
        String roleName = admin.getRole() != null ? admin.getRole().name() : "ADMIN";
        return new AdminActor(admin.getAdminId(), admin.getEmailAddress(), roleName);
    }

    public String actorRoleOrDefault() {
        return role != null && !role.isBlank() ? role : "ADMIN";
    }
}
