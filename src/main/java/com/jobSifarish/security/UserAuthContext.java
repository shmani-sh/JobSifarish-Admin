package com.jobSifarish.security;

import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.exception.UnauthorizedException;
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

    private final UserDAO userDAO;
    private final UserAccountValidator accountValidator;

    /**
     * Gets and validates the currently authenticated UserDO from SecurityContext.
     * Throws UnauthorizedException if not authenticated.
     * Throws ResourceNotFoundException if user doesn't exist.
     * Throws AccountBlockedException / AccountNotVerifiedException if account status is invalid.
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
