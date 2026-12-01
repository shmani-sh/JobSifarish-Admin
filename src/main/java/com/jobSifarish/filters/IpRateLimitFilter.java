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

@Slf4j
@Component
@RequiredArgsConstructor
public class IpRateLimitFilter extends OncePerRequestFilter {

    private static final String AUTH_PREFIX = "/api/admin/auth/";

    private final IpRateLimiterService ipRateLimiterService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || path == null || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        // Only reachable for genuine local traffic now: the IP comes from the socket unless a trusted proxy forwarded it
        String clientIp = ipRateLimiterService.extractClientIp(request);
        RateLimitTier tier = path.startsWith(AUTH_PREFIX) ? RateLimitTier.AUTH : RateLimitTier.GENERAL;
        RateLimitResult result = ipRateLimiterService.checkRateLimit(clientIp, tier);

        response.setHeader("X-RateLimit-Limit", String.valueOf(result.getCapacity()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemainingTokens()));

        if (!result.isAllowed()) {
            log.warn("Rate limit exceeded for IP {} on {} [tier={}]", clientIp, path, tier);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", String.valueOf(result.getRetryAfterSeconds()));
            response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(429,
                    result.getErrorMessage() + " Please retry after " + result.getRetryAfterSeconds() + " second(s).")));
            return;
        }
        filterChain.doFilter(request, response);
    }
}
