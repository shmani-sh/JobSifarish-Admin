package com.jobSifarish.security.ratelimit;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RateLimitResult {
    private final boolean allowed;
    private final long remainingTokens;
    private final int capacity;
    private final long retryAfterSeconds;
    private final String errorMessage;

    public static RateLimitResult allowed(long remainingTokens, int capacity) {
        return RateLimitResult.builder()
                .allowed(true)
                .remainingTokens(remainingTokens)
                .capacity(capacity)
                .retryAfterSeconds(0)
                .errorMessage(null)
                .build();
    }

    public static RateLimitResult denied(int capacity, long retryAfterSeconds, String errorMessage) {
        return RateLimitResult.builder()
                .allowed(false)
                .remainingTokens(0)
                .capacity(capacity)
                .retryAfterSeconds(retryAfterSeconds)
                .errorMessage(errorMessage)
                .build();
    }
}
