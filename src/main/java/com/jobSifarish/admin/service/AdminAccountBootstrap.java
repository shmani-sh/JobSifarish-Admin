package com.jobSifarish.admin.service;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Seeds the initial {@code ADMIN} account ({@code jobsifarish@gmail.com}) in {@code admin_user_model}
 * on startup ONLY when {@code ADMIN_BOOTSTRAP_PASSWORD} is explicitly configured and the account
 * does not already exist. Never hardcodes a fallback password.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountBootstrap {

    private final AdminUserDAO adminUserDAO;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap.email:jobsifarish@gmail.com}")
    private String bootstrapEmail = "jobsifarish@gmail.com";

    @Value("${app.admin.bootstrap.full-name:JobSifarish Admin}")
    private String bootstrapFullName = "JobSifarish Admin";

    @Value("${app.admin.bootstrap.password:}")
    private String bootstrapPassword = "";

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onApplicationReady() {
        bootstrapIfNeeded();
    }

    public boolean bootstrapIfNeeded() {
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.debug("Admin account bootstrap skipped: ADMIN_BOOTSTRAP_PASSWORD is not set");
            return false;
        }
        if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
            log.warn("Admin account bootstrap skipped: app.admin.bootstrap.email is blank");
            return false;
        }

        String normalizedEmail = bootstrapEmail.trim().toLowerCase(Locale.ROOT);
        if (adminUserDAO.findByEmailAddressIgnoreCase(normalizedEmail).isPresent()) {
            return false;
        }

        String employeeCode = adminUserDAO.existsByEmployeeCode("JS-ADMIN-001") ? null : "JS-ADMIN-001";
        String fullName = (bootstrapFullName == null || bootstrapFullName.isBlank())
                ? "JobSifarish Admin"
                : bootstrapFullName.trim();

        AdminUserModel admin = AdminUserModel.builder()
                .employeeCode(employeeCode)
                .emailAddress(normalizedEmail)
                .fullName(fullName)
                .password(passwordEncoder.encode(bootstrapPassword))
                .role(AdminRole.ADMIN)
                .department("Operations")
                .designation("Platform Administrator")
                .employmentStatus("ACTIVE")
                .isActive(true)
                .isUserBlocked(false)
                .isDeleted(false)
                .createdAt(System.currentTimeMillis())
                .build();

        adminUserDAO.save(admin);
        log.info("Bootstrapped initial ADMIN account in admin_user_model for {}", normalizedEmail);
        return true;
    }
}
