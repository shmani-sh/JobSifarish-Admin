package com.jobSifarish.filters;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.ratelimit.IpRateLimiterService;
import com.jobSifarish.security.ratelimit.RateLimitResult;
import com.jobSifarish.security.ratelimit.RateLimitTier;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class IpRateLimitFilter extends OncePerRequestFilter {

    private final IpRateLimiterService ipRateLimiterService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Whitelisted paths exempt from rate limiting
    private static final List<String> WHITELISTED_PREFIXES = List.of(
            "/swagger-ui",
            "/v3/api-docs",
            "/swagger-resources",
            "/webjars",
            "/swagger-admin",
            "/admin/swagger",
            "/swagger-user",
            "/jobsifarish/ws",
            "/chat.html",
            "/mentorship.html",
            "/mentor.html",
            "/learner.html",
            "/favicon.ico"
    );

    // High-risk OTP & verification endpoints (Email/SMS spam vectors)
    private static final List<String> OTP_PREFIXES = List.of(
            "/api/user/email/otp",
            "/api/user/auth/email/otp",
            "/api/signup",
            "/api/password/forgot",
            "/api/user/password/forgot"
    );

    // Auth & credential endpoints (Brute-force & credential stuffing vectors)
    private static final List<String> AUTH_PREFIXES = List.of(
            "/api/user/auth/login",
            "/api/login",
            "/api/user/auth/token/refresh",
            "/api/auth"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // 1. Bypass CORS preflight requests
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();

        // 2. Bypass whitelisted infrastructure endpoints
        if (isWhitelisted(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = ipRateLimiterService.extractClientIp(request);

        // 3. Bypass localhost / loopback addresses for testing and development
        if ("127.0.0.1".equals(clientIp) || "0:0:0:0:0:0:0:1".equals(clientIp) || "::1".equals(clientIp)) {
            filterChain.doFilter(request, response);
            return;
        }

        // 4. Resolve rate limit tier
        RateLimitTier tier = resolveTier(path);
        if (tier == null) {
            filterChain.doFilter(request, response);
            return;
        }

        RateLimitResult result = ipRateLimiterService.checkRateLimit(clientIp, tier);

        // Always attach rate limit metadata headers
        response.setHeader("X-RateLimit-Limit", String.valueOf(result.getCapacity()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemainingTokens()));

        // 5. Enforce rate limit if quota exceeded
        if (!result.isAllowed()) {
            log.warn("Rate limit exceeded for IP: {} on URI: {} [Tier: {}]", clientIp, path, tier);

            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", String.valueOf(result.getRetryAfterSeconds()));

            ApiResponse<Void> errorResponse = ApiResponse.error(
                    "TOO_MANY_REQUESTS",
                    result.getErrorMessage() + " Please retry after " + result.getRetryAfterSeconds() + " second(s)."
            );

            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isWhitelisted(String path) {
        if (path == null) {
            return true;
        }
        for (String prefix : WHITELISTED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private RateLimitTier resolveTier(String path) {
        if (path == null || !path.startsWith("/api/")) {
            return null; // Non-API static traffic is not throttled
        }

        // Tier 2: Sensitive OTP/Email endpoints
        for (String prefix : OTP_PREFIXES) {
            if (path.startsWith(prefix)) {
                return RateLimitTier.OTP;
            }
        }

        // Tier 1: Authentication / Login
        for (String prefix : AUTH_PREFIXES) {
            if (path.startsWith(prefix)) {
                return RateLimitTier.AUTH;
            }
        }

        // Tier 3: All other API endpoints
        return RateLimitTier.GENERAL;
    }
}
