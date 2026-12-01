package com.jobSifarish.security.ratelimit;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.Duration;

@Getter
@RequiredArgsConstructor
public enum RateLimitTier {

    // Login / token refresh: brute-force protection (per IP, per minute)
    AUTH(10, Duration.ofMinutes(1), "Too many login attempts from your network. Please wait a moment before trying again."),

    // Every other admin API call. Sized for a dashboard that fires several calls per screen.
    GENERAL(300, Duration.ofMinutes(1), "Too many requests from your network. Please slow down.");

    private final int capacity;
    private final Duration window;
    private final String errorMessage;
}
