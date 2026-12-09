package com.jobSifarish.security;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.exception.UnauthorizedException;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class UserAuthContext {

    private final AdminUserDAO adminUserDAO;
    private final UserDAO userDAO;
    private final UserAccountValidator accountValidator;

    /**
     * Resolves and validates the currently authenticated internal admin/moderator from {@code public.admin_user_model}.
     */
    public AdminUserModel getAuthenticatedAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new UnauthorizedException("User is not authenticated. Please log in.");
        }

        if (auth.getPrincipal() instanceof AdminUserDetails adminDetails) {
            AdminUserModel admin = adminDetails.getAdminUserModel();
            accountValidator.validateAdminStatus(admin);
            return admin;
        }

        String email = auth.getName();
        AdminUserModel admin = adminUserDAO.findByEmailAddressIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Administrator account not found for: " + email));
        accountValidator.validateAdminStatus(admin);
        return admin;
    }

    /**
     * Gets and validates a platform UserDO from SecurityContext when present.
     */
    public UserDO getAuthenticatedUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new UnauthorizedException("User is not authenticated. Please log in.");
        }

        if (auth.getPrincipal() instanceof CustomUserDetails customUser) {
            UserDO user = customUser.getUserDO();
            accountValidator.validateAccountStatus(user);
            return user;
        }

        String email = auth.getName();
        UserDO user = userDAO.findByEmailAddressVerified(email);
        if (user == null) {
            user = userDAO.findByEmailAddress(email);
            if (user == null) {
                throw new ResourceNotFoundException("User account not found for: " + email);
            }
        }

        accountValidator.validateAccountStatus(user);
        return user;
    }

    /**
     * Retrieves optional authenticated UserDO for public/hybrid endpoints.
     */
    public Optional<UserDO> getOptionalAuthenticatedUser() {
        try {
            return Optional.ofNullable(getAuthenticatedUser());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /**
     * Returns the authenticated user's email without querying the database.
     */
    public String getAuthenticatedEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new UnauthorizedException("User is not authenticated. Please log in.");
        }
        return auth.getName();
    }
}
