package com.jobSifarish.security.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Per-IP fixed-window rate limiting backed by {@link ExpiringCounterStore} (Redis, shared across instances).
 *
 * <p>Client IP resolution only trusts forwarding headers when the TCP peer is one of the configured
 * reverse proxies (nginx on the same host by default). A client talking to the app directly cannot
 * spoof {@code X-Forwarded-For: 127.0.0.1} to bypass limits any more.</p>
 */
@Service
public class IpRateLimiterService {

    private final ExpiringCounterStore counters;
    private final Set<String> trustedProxies;
    private final boolean trustCloudflare;

    public IpRateLimiterService(ExpiringCounterStore counters,
                                @Value("${app.security.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}") String trustedProxies,
                                @Value("${app.security.trust-cloudflare-header:false}") boolean trustCloudflare) {
        this.counters = counters;
        this.trustedProxies = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.trustCloudflare = trustCloudflare;
    }

    public RateLimitResult checkRateLimit(String clientIp, RateLimitTier tier) {
        String key = "rl:" + tier.name() + ":" + clientIp;
        long used = counters.increment(key, tier.getWindow());
        if (used <= tier.getCapacity()) {
            return RateLimitResult.allowed(tier.getCapacity() - used, tier.getCapacity());
        }
        return RateLimitResult.denied(tier.getCapacity(), counters.secondsToReset(key), tier.getErrorMessage());
    }

    public String extractClientIp(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        if (peer == null || !trustedProxies.contains(peer)) {
            return peer;
        }
        if (trustCloudflare) {
            String cf = request.getHeader("CF-Connecting-IP");
            if (cf != null && !cf.isBlank()) {
                return cf.trim();
            }
        }
        // nginx: proxy_set_header X-Real-IP $remote_addr  (overwrites anything the client sent)
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        // X-Forwarded-For: client-supplied values come first; the right-most entry not added by our own proxies is the real client
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            for (int i = hops.length - 1; i >= 0; i--) {
                String hop = hops[i].trim();
                if (!hop.isEmpty() && !trustedProxies.contains(hop)) {
                    return hop;
                }
            }
        }
        return peer;
    }
}
