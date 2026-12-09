package com.jobSifarish.admin;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.admin.service.AdminAccountBootstrap;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminAccountBootstrapTest {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void skipsWhenBootstrapPasswordIsBlank() {
        AdminUserDAO dao = mock(AdminUserDAO.class);
        AdminAccountBootstrap bootstrap = new AdminAccountBootstrap(dao, passwordEncoder);
        ReflectionTestUtils.setField(bootstrap, "bootstrapPassword", "  ");

        assertThat(bootstrap.bootstrapIfNeeded()).isFalse();
        verifyNoInteractions(dao);
    }

    @Test
    void skipsWhenBootstrapAdminAlreadyExists() {
        AdminUserDAO dao = mock(AdminUserDAO.class);
        when(dao.findByEmailAddressIgnoreCase("jobsifarish@gmail.com"))
                .thenReturn(Optional.of(AdminUserModel.builder().adminId(1L).emailAddress("jobsifarish@gmail.com").build()));
        AdminAccountBootstrap bootstrap = new AdminAccountBootstrap(dao, passwordEncoder);
        ReflectionTestUtils.setField(bootstrap, "bootstrapPassword", "Str0ng!Passw0rd");

        assertThat(bootstrap.bootstrapIfNeeded()).isFalse();
        verify(dao, never()).save(any());
    }

    @Test
    void createsBootstrapAdminIdempotentlyWhenPasswordIsSetAndAccountDoesNotExist() {
        AdminUserDAO dao = mock(AdminUserDAO.class);
        when(dao.findByEmailAddressIgnoreCase("jobsifarish@gmail.com")).thenReturn(Optional.empty());
        when(dao.existsByEmployeeCode("JS-ADMIN-001")).thenReturn(false);

        AdminAccountBootstrap bootstrap = new AdminAccountBootstrap(dao, passwordEncoder);
        ReflectionTestUtils.setField(bootstrap, "bootstrapPassword", "Str0ng!Passw0rd");

        assertThat(bootstrap.bootstrapIfNeeded()).isTrue();

        ArgumentCaptor<AdminUserModel> captor = ArgumentCaptor.forClass(AdminUserModel.class);
        verify(dao).save(captor.capture());
        AdminUserModel saved = captor.getValue();
        assertThat(saved.getEmailAddress()).isEqualTo("jobsifarish@gmail.com");
        assertThat(saved.getFullName()).isEqualTo("JobSifarish Admin");
        assertThat(saved.getEmployeeCode()).isEqualTo("JS-ADMIN-001");
        assertThat(saved.getDepartment()).isEqualTo("Operations");
        assertThat(saved.getRole()).isEqualTo(AdminRole.ADMIN);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.isUserBlocked()).isFalse();
        assertThat(saved.isDeleted()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(passwordEncoder.matches("Str0ng!Passw0rd", saved.getPassword())).isTrue();
    }
}
