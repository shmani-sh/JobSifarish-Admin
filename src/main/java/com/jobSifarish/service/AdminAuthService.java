package com.jobSifarish.service;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.SignupRequestDTO;
import com.jobSifarish.dto.UserSummaryDTO;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.enums.UserStatus;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.exception.UnauthorizedException;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.CustomUserDetails;
import com.jobSifarish.security.LoginAttemptService;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import com.jobSifarish.user.entity.RefreshTokenDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.MyUserDetailService;
import com.jobSifarish.user.service.RefreshTokenService;
import com.jobSifarish.util.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Staff authentication. Only ADMIN / MODERATOR accounts can log in here; tokens issued carry the admin
 * audience/scope. Repeated failures lock the account temporarily. New staff accounts can only be created
 * by an authenticated ADMIN (the first admin is seeded by DB script).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttempts;
    private final JwtUtils jwtUtils;
    private final RefreshTokenService refreshTokenService;
    private final MyUserDetailService userDetailService;
    private final UserDAO userDAO;
    private final PasswordEncoder passwordEncoder;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase(Locale.ROOT);
        loginAttempts.assertNotLocked(email);

        CustomUserDetails details;
        try {
            details = (CustomUserDetails) authenticationManager
                    .authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()))
                    .getPrincipal();
        } catch (AuthenticationException | com.jobSifarish.exception.AccountBlockedException
                 | com.jobSifarish.exception.AccountNotVerifiedException e) {
            loginAttempts.recordFailure(email);
            log.warn("Admin login failed for {}: {}", email, e.getClass().getSimpleName());
            // same message for unknown email / wrong password / blocked, so accounts cannot be enumerated
            throw new UnauthorizedException("Invalid administrator email or password");
        }

        UserDO user = details.getUserDO();
        if (!CurrentAdmin.isStaff(user.getUserRole())) {
            loginAttempts.recordFailure(email);
            log.warn("Non-staff account attempted admin login: {}", email);
            throw new UnauthorizedException("Invalid administrator email or password");
        }
        loginAttempts.reset(email);
        return issueTokens(details, user);
    }

    @Transactional
    public LoginResponse refresh(String refreshToken) {
        RefreshTokenDO token = refreshTokenService.verifyExpiration(refreshTokenService.findByToken(refreshToken));
        UserDO user = token.getUser();
        // re-validates blocked / deleted / role on every refresh
        CustomUserDetails details = (CustomUserDetails) userDetailService.loadUserByUsername(user.getEmailAddress());
        if (!CurrentAdmin.isStaff(details.getUserDO().getUserRole())) {
            refreshTokenService.deleteByToken(refreshToken);
            throw new UnauthorizedException("Account no longer has administrator access");
        }
        return issueTokens(details, details.getUserDO());
    }

    @Transactional
    public void logout() {
        refreshTokenService.deleteByUser(currentAdmin.get());
    }

    @Transactional
    public UserSummaryDTO createStaffAccount(SignupRequestDTO request) {
        if (request.getRole() != Role.ADMIN && request.getRole() != Role.MODERATOR) {
            throw BusinessException.badRequest("Staff accounts can only have the ADMIN or MODERATOR role");
        }
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userDAO.findByEmailAddress(email) != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        UserDO staff = new UserDO();
        staff.setFullName(request.getFullName().trim());
        staff.setEmailAddress(email);
        staff.setPassword(passwordEncoder.encode(request.getPassword()));
        staff.setMobileNumber(request.getPhoneNumber() != null && !request.getPhoneNumber().isBlank() ? request.getPhoneNumber().trim() : null);
        staff.setUserRole(request.getRole());
        staff.setEmailVerified(true);
        staff.setUserBlocked(false);
        staff.setAvailableForSession(false);
        staff.setMentorVerified(false);
        staff.setUserStatus(UserStatus.OFFLINE);
        staff.setJobProfileName(request.getRole() == Role.ADMIN ? "Administrator" : "Moderator");
        UserDO saved = userDAO.save(staff);

        audit.record("STAFF_ACCOUNT_CREATED", AuditTarget.ADMIN_ACCOUNT, saved.getUserId(), null,
                AdminAuditService.snapshot("email", email, "role", request.getRole()), null);
        return UserAdminService.toSummary(saved, 0);
    }

    private LoginResponse issueTokens(CustomUserDetails details, UserDO user) {
        String jwt = jwtUtils.generateAdminToken(details);
        RefreshTokenDO refresh = refreshTokenService.createRefreshToken(user);
        return LoginResponse.builder()
                .authorizationToken(jwt)
                .refreshToken(refresh.getToken())
                .email(user.getEmailAddress())
                .fullName(user.getFullName())
                .role(user.getUserRole().name())
                .build();
    }
}
