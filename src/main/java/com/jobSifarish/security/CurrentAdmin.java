package com.jobSifarish.security;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.ForbiddenException;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/**
 * Resolves the administrator/moderator performing the current request.
 * Never falls back to a placeholder identity: if there is no authenticated staff member,
 * the action is refused, so every audit entry names a real person.
 */
@Component
@RequiredArgsConstructor
public class CurrentAdmin {

    private final UserAuthContext userAuthContext;

    public UserDO get() {
        UserDO user = userAuthContext.getAuthenticatedUser();
        if (!isStaff(user.getUserRole())) {
            throw new ForbiddenException("Only administrators or moderators can perform this action");
        }
        return user;
    }

    public boolean isAdmin() {
        return get().getUserRole() == Role.ADMIN;
    }

    public static boolean isStaff(Role role) {
        return role == Role.ADMIN || role == Role.MODERATOR;
    }

    public static boolean isStaff(UserDetails details) {
        for (GrantedAuthority authority : details.getAuthorities()) {
            String name = authority.getAuthority();
            if (Role.ADMIN.getAuthority().equals(name) || Role.MODERATOR.getAuthority().equals(name)) {
                return true;
            }
        }
        return false;
    }
}
