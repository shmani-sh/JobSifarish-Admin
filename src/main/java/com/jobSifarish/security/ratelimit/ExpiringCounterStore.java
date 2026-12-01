package com.jobSifarish.security.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Counters that expire after a fixed window. Stored in Redis so every admin instance shares the same
 * counts (rate limits and login lockouts can't be bypassed by hitting another instance). If Redis is
 * unreachable, it degrades to a local in-memory store instead of failing requests.
 */
@Slf4j
@Component
public class ExpiringCounterStore {

    private static final String PREFIX = "jsadmin:";

    private final StringRedisTemplate redis;
    private final Map<String, LocalCounter> local = new ConcurrentHashMap<>();
    private volatile long redisRetryAfter = 0L;

    public ExpiringCounterStore(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redis = redisProvider.getIfAvailable();
    }

    /** Increments the counter, starting a new window of {@code window} if it did not exist. Returns the new value. */
    public long increment(String key, Duration window) {
        String fullKey = PREFIX + key;
        if (redisUsable()) {
            try {
                Long value = redis.opsForValue().increment(fullKey);
                if (value != null && value == 1L) {
                    redis.expire(fullKey, window);
                }
                return value == null ? 1L : value;
            } catch (RuntimeException e) {
                markRedisDown(e);
            }
        }
        long now = System.currentTimeMillis();
        LocalCounter counter = local.compute(fullKey, (k, existing) ->
                (existing == null || existing.expiresAt <= now) ? new LocalCounter(now + window.toMillis()) : existing);
        synchronized (counter) {
            return ++counter.count;
        }
    }

    public long get(String key) {
        String fullKey = PREFIX + key;
        if (redisUsable()) {
            try {
                String value = redis.opsForValue().get(fullKey);
                return value == null ? 0L : Long.parseLong(value);
            } catch (RuntimeException e) {
                markRedisDown(e);
            }
        }
        LocalCounter counter = local.get(fullKey);
        return (counter == null || counter.expiresAt <= System.currentTimeMillis()) ? 0L : counter.count;
    }

    /** Seconds until the counter window ends (minimum 1 while it exists). */
    public long secondsToReset(String key) {
        String fullKey = PREFIX + key;
        if (redisUsable()) {
            try {
                Long ttl = redis.getExpire(fullKey, TimeUnit.SECONDS);
                return ttl == null || ttl < 1 ? 1L : ttl;
            } catch (RuntimeException e) {
                markRedisDown(e);
            }
        }
        LocalCounter counter = local.get(fullKey);
        if (counter == null) {
            return 1L;
        }
        return Math.max(1L, TimeUnit.MILLISECONDS.toSeconds(counter.expiresAt - System.currentTimeMillis()));
    }

    public void reset(String key) {
        String fullKey = PREFIX + key;
        local.remove(fullKey);
        if (redisUsable()) {
            try {
                redis.delete(fullKey);
            } catch (RuntimeException e) {
                markRedisDown(e);
            }
        }
    }

    @Scheduled(fixedRate = 10 * 60 * 1000)
    public void purgeExpiredLocalCounters() {
        long now = System.currentTimeMillis();
        local.entrySet().removeIf(entry -> entry.getValue().expiresAt <= now);
    }

    private boolean redisUsable() {
        return redis != null && System.currentTimeMillis() >= redisRetryAfter;
    }

    private void markRedisDown(RuntimeException e) {
        // back off for 30s so a Redis outage does not add a timeout to every request
        redisRetryAfter = System.currentTimeMillis() + 30_000L;
        log.warn("Redis unavailable for rate-limit/lockout counters, using in-memory fallback for 30s: {}", e.getMessage());
    }

    private static final class LocalCounter {
        private final long expiresAt;
        private long count;

        private LocalCounter(long expiresAt) {
            this.expiresAt = expiresAt;
        }
    }
}
