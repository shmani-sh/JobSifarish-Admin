package com.jobSifarish.security.ratelimit;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.concurrent.TimeUnit;

@Getter
@RequiredArgsConstructor
public enum RateLimitTier {

    // Tier 1: Auth & Login (Brute-force protection: max 5 attempts/min per IP)
    AUTH(5, 5, TimeUnit.MINUTES.toMillis(1), "Too many login or authentication attempts. Please wait a moment before trying again."),

    // Tier 2: OTP Generation & Sensitive Actions (SMS/Email abuse protection: max 5 requests/min per IP)
    OTP(5, 5, TimeUnit.MINUTES.toMillis(1), "Too many OTP or verification requests. Please wait a minute before requesting another."),

    // Tier 3: General API Traffic (Scraping, DoS, and bot flood protection: max 30 requests/min per IP)
    GENERAL(30, 30, TimeUnit.MINUTES.toMillis(1), "Too many requests from your network. Please slow down.");

    private final int capacity;
    private final int refillTokens;
    private final long refillPeriodMs;
    private final String errorMessage;
}
