package com.jobSifarish.security;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * Account lockout for the admin login. After {@code maxFailures} wrong passwords for the same email
 * (from any IP), logins for that account are refused until the lock window passes. This stops slow,
 * distributed password guessing that a per-IP rate limit alone cannot catch.
 */
@Service
public class LoginAttemptService {

    private final ExpiringCounterStore counters;
    private final int maxFailures;
    private final Duration lockWindow;

    public LoginAttemptService(ExpiringCounterStore counters,
                               @Value("${app.security.login.max-failures:5}") int maxFailures,
                               @Value("${app.security.login.lock-minutes:15}") long lockMinutes) {
        this.counters = counters;
        this.maxFailures = maxFailures;
        this.lockWindow = Duration.ofMinutes(lockMinutes);
    }

    public void assertNotLocked(String email) {
        String key = key(email);
        if (counters.get(key) >= maxFailures) {
            long minutes = Math.max(1, counters.secondsToReset(key) / 60);
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                    "Account temporarily locked after repeated failed logins. Try again in about " + minutes + " minute(s).");
        }
    }

    public void recordFailure(String email) {
        counters.increment(key(email), lockWindow);
    }

    public void reset(String email) {
        counters.reset(key(email));
    }

    private String key(String email) {
        return "login-fail:" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }
}
