package com.jobSifarish.security;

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
        u.setUserRole(role);
        return u;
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
        UserDAO userDAO = mock(UserDAO.class);
        StaffGuard guard = new StaffGuard(userDAO);
        UserDO admin = user(1, Role.ADMIN);
        UserDO otherAdmin = user(2, Role.ADMIN);
        UserDO moderator = user(3, Role.MODERATOR);
        UserDO member = user(4, Role.USER);

        assertThatThrownBy(() -> guard.assertCanModerate(admin, admin)).hasMessageContaining("own account");
        assertThatThrownBy(() -> guard.assertCanModerate(moderator, otherAdmin)).hasMessageContaining("Only an administrator");
        guard.assertCanModerate(moderator, member);
        guard.assertCanModerate(admin, otherAdmin);

        when(userDAO.countActiveByRole(Role.ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> guard.assertNotLastActiveAdmin(otherAdmin)).hasMessageContaining("last active administrator");
        when(userDAO.countActiveByRole(Role.ADMIN)).thenReturn(2L);
        guard.assertNotLastActiveAdmin(otherAdmin);
    }
}
