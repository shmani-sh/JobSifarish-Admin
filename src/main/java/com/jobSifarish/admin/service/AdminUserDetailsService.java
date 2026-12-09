package com.jobSifarish.admin.service;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.security.AdminUserDetails;
import com.jobSifarish.security.UserAccountValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Loads internal admin/moderator accounts strictly from {@code public.admin_user_model}.
 */
@Service
@Primary
@RequiredArgsConstructor
public class AdminUserDetailsService implements UserDetailsService {

    private final AdminUserDAO adminUserDAO;
    private final UserAccountValidator accountValidator;

    @Override
    public UserDetails loadUserByUsername(String username) {
        String normalizedEmail = username == null ? "" : username.trim();
        AdminUserModel adminUser = adminUserDAO.findByEmailAddressIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid administrator email or password"));

        accountValidator.validateAdminStatus(adminUser);

        AdminRole role = adminUser.getRole() != null ? adminUser.getRole() : AdminRole.MODERATOR;
        List<GrantedAuthority> authorities = Collections.singletonList(new SimpleGrantedAuthority(role.getAuthority()));
        return new AdminUserDetails(adminUser, authorities);
    }
}
