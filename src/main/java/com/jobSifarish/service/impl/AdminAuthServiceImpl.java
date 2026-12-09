package com.jobSifarish.service.impl;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.dto.ChangePasswordRequestDTO;
import com.jobSifarish.admin.entity.AdminRefreshTokenDO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.admin.service.AdminRefreshTokenService;
import com.jobSifarish.admin.service.AdminUserDetailsService;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.SignupRequestDTO;
import com.jobSifarish.dto.UserSummaryDTO;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.exception.UnauthorizedException;
import com.jobSifarish.security.AdminUserDetails;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.LoginAttemptService;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.service.AdminAuthService;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import com.jobSifarish.util.HashIdUtil;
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
 * Internal employee/staff authentication against {@code public.admin_user_model}.
 * Only internal staff accounts (ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE) can log in here;
 * customer accounts in {@code public.userdo} are completely isolated. New staff accounts can only be
 * created by an authenticated ADMIN.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttempts;
    private final JwtUtils jwtUtils;
    private final AdminRefreshTokenService adminRefreshTokenService;
    private final AdminUserDetailsService adminUserDetailsService;
    private final AdminUserDAO adminUserDAO;
    private final PasswordEncoder passwordEncoder;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase(Locale.ROOT);
        loginAttempts.assertNotLocked(email);

        AdminUserDetails details;
        try {
            Object principal = authenticationManager
                    .authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()))
                    .getPrincipal();
            if (!(principal instanceof AdminUserDetails adminDetails)) {
                throw new UnauthorizedException("Invalid administrator email or password");
            }
            details = adminDetails;
        } catch (AuthenticationException | com.jobSifarish.exception.AccountBlockedException
                 | com.jobSifarish.exception.AccountNotVerifiedException e) {
            loginAttempts.recordFailure(email);
            log.warn("Admin login failed for {}: {}", email, e.getClass().getSimpleName());
            // same message for unknown email / wrong password / blocked, so accounts cannot be enumerated
            throw new UnauthorizedException("Invalid administrator email or password");
        }

        AdminUserModel admin = details.getAdminUserModel();
        if (!CurrentAdmin.isStaff(admin.getRole())) {
            loginAttempts.recordFailure(email);
            log.warn("Non-staff account attempted admin login: {}", email);
            throw new UnauthorizedException("Invalid administrator email or password");
        }

        loginAttempts.reset(email);
        admin.setLastLoginAt(System.currentTimeMillis());
        if (admin.getCreatedAt() == null) {
            admin.setCreatedAt(admin.getLastLoginAt());
        }
        admin = adminUserDAO.save(admin);

        return issueTokens(details, admin);
    }

    @Override
    @Transactional
    public LoginResponse refresh(String refreshToken) {
        AdminRefreshTokenDO token = adminRefreshTokenService.verifyExpiration(
                adminRefreshTokenService.findByToken(refreshToken));
        AdminUserModel admin = token.getAdminUser();
        // re-validates active / blocked / deleted / role on every refresh
        AdminUserDetails details = (AdminUserDetails) adminUserDetailsService.loadUserByUsername(admin.getEmailAddress());
        if (!CurrentAdmin.isStaff(details.getAdminUserModel().getRole())) {
            adminRefreshTokenService.deleteByToken(refreshToken);
            throw new UnauthorizedException("Account no longer has administrator access");
        }
        return issueTokens(details, details.getAdminUserModel());
    }

    @Override
    @Transactional
    public void logout() {
        AdminUserModel admin = adminUserDAO.findById(currentAdmin.get().getAdminId())
                .orElseThrow(() -> new UnauthorizedException("Administrator account not found"));
        admin.setTokenVersion(admin.getTokenVersion() + 1L);
        admin.setUpdatedAt(System.currentTimeMillis());
        adminUserDAO.save(admin);
        adminRefreshTokenService.deleteByAdmin(admin);
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequestDTO request) {
        AdminUserModel admin = adminUserDAO.findById(currentAdmin.get().getAdminId())
                .orElseThrow(() -> new UnauthorizedException("Administrator account not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), admin.getPassword())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.getNewPassword(), admin.getPassword())) {
            throw BusinessException.badRequest("New password must be different from current password");
        }

        admin.setPassword(passwordEncoder.encode(request.getNewPassword()));
        admin.setTokenVersion(admin.getTokenVersion() + 1L);
        admin.setUpdatedByAdminId(admin.getAdminId());
        admin.setUpdatedAt(System.currentTimeMillis());
        adminUserDAO.save(admin);

        // Revoke active refresh tokens after password change
        adminRefreshTokenService.deleteByAdmin(admin);

        audit.record("ADMIN_PASSWORD_CHANGED", AuditTarget.ADMIN_ACCOUNT, admin.getAdminId(),
                null, AdminAuditService.snapshot("email", admin.getEmailAddress()),
                "Password changed via admin panel");
    }

    @Override
    @Transactional
    public UserSummaryDTO createStaffAccount(SignupRequestDTO request) {
        if (!CurrentAdmin.isStaff(request.getRole())) {
            throw BusinessException.badRequest(
                    "Staff accounts can only have the ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE role");
        }
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (adminUserDAO.findByEmailAddressIgnoreCase(email).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "An admin account with this email already exists");
        }

        String phone = request.getPhoneNumber() != null && !request.getPhoneNumber().isBlank()
                ? request.getPhoneNumber().trim() : null;
        if (phone != null && adminUserDAO.existsByMobileNumber(phone)) {
            throw new BusinessException(HttpStatus.CONFLICT, "An admin account with this mobile number already exists");
        }

        String empCode = request.getEmployeeCode() != null && !request.getEmployeeCode().isBlank()
                ? request.getEmployeeCode().trim() : null;
        if (empCode != null && adminUserDAO.existsByEmployeeCodeIgnoreCase(empCode)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Employee code already exists");
        }

        AdminUserModel creator = currentAdmin.get();
        AdminRole targetRole = AdminRole.fromString(request.getRole().name());
        String defaultDesignation = switch (targetRole) {
            case ADMIN -> "Platform Administrator";
            case FINANCE -> "Finance Manager";
            case OPERATIONS -> "Operations Manager";
            case SUPPORT -> "Customer Support";
            case COMPLIANCE -> "Compliance & Safety Officer";
        };
        long now = System.currentTimeMillis();

        AdminUserModel staff = AdminUserModel.builder()
                .fullName(request.getFullName().trim())
                .emailAddress(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .mobileNumber(phone)
                .employeeCode(empCode)
                .department(trimOrNull(request.getDepartment()))
                .designation(trimOrNull(request.getDesignation()) != null
                        ? trimOrNull(request.getDesignation())
                        : defaultDesignation)
                .employmentType(trimOrNull(request.getEmploymentType()))
                .employmentStatus("ACTIVE")
                .workLocation(trimOrNull(request.getWorkLocation()))
                .role(targetRole)
                .isActive(true)
                .isUserBlocked(false)
                .isDeleted(false)
                .createdByAdminId(creator.getAdminId())
                .createdAt(now)
                .build();
        AdminUserModel saved = adminUserDAO.save(staff);

        audit.record("STAFF_ACCOUNT_CREATED", AuditTarget.ADMIN_ACCOUNT, saved.getAdminId(), null,
                AdminAuditService.snapshot("email", email, "role", targetRole.name()), null);

        Role summaryRole = Role.valueOf(targetRole.name());
        return UserSummaryDTO.builder()
                .userId(HashIdUtil.encode(saved.getAdminId()))
                .numericId(saved.getAdminId())
                .fullName(saved.getFullName())
                .email(saved.getEmailAddress())
                .phoneNumber(saved.getMobileNumber())
                .role(summaryRole)
                .headline(saved.getDesignation())
                .isBlocked(saved.isUserBlocked())
                .isDeleted(saved.isDeleted())
                .deletedAt(saved.getDeletedAt())
                .createdAt(saved.getCreatedAt())
                .lastLoginAt(saved.getLastLoginAt())
                .build();
    }

    private LoginResponse issueTokens(AdminUserDetails details, AdminUserModel admin) {
        String jwt = jwtUtils.generateAdminToken(details, admin.getTokenVersion());
        AdminRefreshTokenDO refresh = adminRefreshTokenService.createRefreshToken(admin);
        return LoginResponse.builder()
                .authorizationToken(jwt)
                .refreshToken(refresh.getToken())
                .email(admin.getEmailAddress())
                .fullName(admin.getFullName())
                .role(admin.getRole() != null ? admin.getRole().name() : AdminRole.SUPPORT.name())
                .build();
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
