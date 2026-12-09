package com.jobSifarish.security;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.ratelimit.IpRateLimiterService;
import com.jobSifarish.security.ratelimit.RateLimitTier;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityRulesTest {

    @SuppressWarnings("unchecked")
    private static ExpiringCounterStore localCounters() {
        ObjectProvider<StringRedisTemplate> none = mock(ObjectProvider.class);
        return new ExpiringCounterStore(none); // no Redis -> in-memory fallback
    }

    private static UserDO user(long id, Role role) {
        UserDO u = new UserDO();
        u.setUserId(id);
        u.setEmailAddress("user" + id + "@example.com");
        u.setUserRole(role);
        return u;
    }

    private static AdminUserModel adminUser(long id, AdminRole role) {
        return AdminUserModel.builder()
                .adminId(id)
                .emailAddress("admin" + id + "@example.com")
                .fullName("Admin " + id)
                .password("encoded")
                .role(role)
                .isActive(true)
                .build();
    }

    @Test
    void spoofedForwardingHeadersFromUntrustedClientsAreIgnored() {
        IpRateLimiterService limiter = new IpRateLimiterService(localCounters(), "127.0.0.1", false);
        MockHttpServletRequest direct = new MockHttpServletRequest();
        direct.setRemoteAddr("203.0.113.9");
        direct.addHeader("X-Forwarded-For", "127.0.0.1");
        direct.addHeader("X-Real-IP", "127.0.0.1");
        direct.addHeader("CF-Connecting-IP", "127.0.0.1");

        assertThat(limiter.extractClientIp(direct)).isEqualTo("203.0.113.9");
    }

    @Test
    void behindTrustedNginxTheRealClientIpIsUsed() {
        IpRateLimiterService limiter = new IpRateLimiterService(localCounters(), "127.0.0.1", false);
        MockHttpServletRequest viaProxy = new MockHttpServletRequest();
        viaProxy.setRemoteAddr("127.0.0.1");
        viaProxy.addHeader("X-Forwarded-For", "1.1.1.1, 198.51.100.7"); // client-supplied first, nginx-added last
        assertThat(limiter.extractClientIp(viaProxy)).isEqualTo("198.51.100.7");

        viaProxy.addHeader("X-Real-IP", "198.51.100.8");
        assertThat(limiter.extractClientIp(viaProxy)).isEqualTo("198.51.100.8");
    }

    @Test
    void rateLimitBlocksAfterCapacity() {
        IpRateLimiterService limiter = new IpRateLimiterService(localCounters(), "127.0.0.1", false);
        for (int i = 0; i < RateLimitTier.AUTH.getCapacity(); i++) {
            assertThat(limiter.checkRateLimit("198.51.100.1", RateLimitTier.AUTH).isAllowed()).isTrue();
        }
        assertThat(limiter.checkRateLimit("198.51.100.1", RateLimitTier.AUTH).isAllowed()).isFalse();
        assertThat(limiter.checkRateLimit("198.51.100.2", RateLimitTier.AUTH).isAllowed()).isTrue();
    }

    @Test
    void accountLocksAfterRepeatedFailuresAndUnlocksOnSuccess() {
        LoginAttemptService attempts = new LoginAttemptService(localCounters(), 3, 15);
        attempts.recordFailure("Admin@Example.com");
        attempts.recordFailure("admin@example.com");
        attempts.assertNotLocked("admin@example.com");
        attempts.recordFailure("admin@example.com");
        assertThatThrownBy(() -> attempts.assertNotLocked("ADMIN@example.com"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("locked");
        attempts.reset("admin@example.com");
        attempts.assertNotLocked("admin@example.com");
    }

    @Test
    void staffGuardRules() {
        AdminUserDAO adminUserDAO = mock(AdminUserDAO.class);
        UserDAO userDAO = mock(UserDAO.class);
        StaffGuard guard = new StaffGuard(adminUserDAO, userDAO);
        AdminUserModel admin = adminUser(1, AdminRole.ADMIN);
        AdminUserModel otherAdmin = adminUser(2, AdminRole.ADMIN);
        AdminUserModel operations = adminUser(3, AdminRole.OPERATIONS);
        AdminUserModel compliance = adminUser(4, AdminRole.COMPLIANCE);
        UserDO member = user(5, Role.USER);
        UserDO legacyStaffUser = user(6, Role.OPERATIONS);

        assertThatThrownBy(() -> guard.assertCanModerate(admin, admin)).hasMessageContaining("own account");
        assertThatThrownBy(() -> guard.assertCanModerate(operations, otherAdmin)).hasMessageContaining("Only an administrator");
        assertThatThrownBy(() -> guard.assertCanModerate(compliance, legacyStaffUser)).hasMessageContaining("Only an administrator");
        guard.assertCanModerate(operations, member);
        guard.assertCanModerate(compliance, member);
        guard.assertCanModerate(admin, otherAdmin);
        guard.assertCanModerate(admin, member);

        when(adminUserDAO.countActiveByRole(AdminRole.ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> guard.assertNotLastActiveAdmin(otherAdmin)).hasMessageContaining("last active administrator");
        when(adminUserDAO.countActiveByRole(AdminRole.ADMIN)).thenReturn(2L);
        guard.assertNotLastActiveAdmin(otherAdmin);
    }
}
