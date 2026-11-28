package com.jobSifarish.security.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class IpRateLimiterService {

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    /**
     * Checks rate limit for a client IP under a specific tier.
     * Consumes 1 token if available and returns detailed result.
     *
     * @param clientIp client IP address
     * @param tier     rate limit tier (AUTH, OTP, GENERAL)
     * @return RateLimitResult indicating whether request is allowed and metadata
     */
    public RateLimitResult checkRateLimit(String clientIp, RateLimitTier tier) {
        String key = tier.name() + ":" + clientIp;
        TokenBucket bucket = buckets.computeIfAbsent(
                key,
                k -> new TokenBucket(tier.getCapacity(), tier.getRefillTokens(), tier.getRefillPeriodMs())
        );

        boolean allowed = bucket.tryConsume(1);
        if (allowed) {
            return RateLimitResult.allowed(bucket.getAvailableTokens(), bucket.getCapacity());
        } else {
            return RateLimitResult.denied(bucket.getCapacity(), bucket.getSecondsUntilNextToken(), tier.getErrorMessage());
        }
    }

    /**
     * Legacy helper method for single-bucket check.
     */
    public boolean allowRequest(String clientIp) {
        RateLimitResult result = checkRateLimit(clientIp, RateLimitTier.OTP);
        return result.isAllowed();
    }

    /**
     * Extracts the real client IP address, handling Cloudflare, proxies, load balancers, and direct connections.
     *
     * @param request HTTP servlet request
     * @return client IP string
     */
    public String extractClientIp(HttpServletRequest request) {
        // Cloudflare
        String cfConnectingIp = request.getHeader("CF-Connecting-IP");
        if (cfConnectingIp != null && !cfConnectingIp.isBlank()) {
            return cfConnectingIp.trim();
        }

        // Standard proxy / load balancer forwarded header
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }

        // Nginx / AWS ALB
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isBlank()) {
            return xRealIp.trim();
        }

        return request.getRemoteAddr();
    }

    /**
     * Housekeeping: Purge buckets that haven't been accessed for over 1 hour.
     * Runs every 30 minutes to keep memory footprint minimal.
     */
    @Scheduled(fixedRate = 30 * 60 * 1000)
    public void cleanupStaleBuckets() {
        long oneHourAgo = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1);
        int initialSize = buckets.size();
        buckets.entrySet().removeIf(entry -> entry.getValue().getLastAccessTimestamp() < oneHourAgo);
        int removed = initialSize - buckets.size();
        if (removed > 0) {
            log.info("Rate limiter pruned {} inactive IP buckets. Active buckets: {}", removed, buckets.size());
        }
    }

    /**
     * Resets all rate limit buckets (useful for test environments).
     */
    public void resetAllBuckets() {
        buckets.clear();
    }
}
