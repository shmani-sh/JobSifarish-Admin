package com.jobSifarish.security.ratelimit;

import java.util.concurrent.TimeUnit;

public class TokenBucket {

    private final int capacity;
    private final double refillRatePerMs;
    private double tokens;
    private long lastRefillTimestamp;
    private long lastAccessTimestamp;

    public TokenBucket(int capacity, int refillTokens, long refillPeriodMillis) {
        this.capacity = capacity;
        this.tokens = capacity;
        this.refillRatePerMs = (double) refillTokens / refillPeriodMillis;
        long now = System.currentTimeMillis();
        this.lastRefillTimestamp = now;
        this.lastAccessTimestamp = now;
    }

    public synchronized boolean tryConsume(int tokensToConsume) {
        refill();
        this.lastAccessTimestamp = System.currentTimeMillis();
        if (tokens >= tokensToConsume) {
            tokens -= tokensToConsume;
            return true;
        }
        return false;
    }

    public synchronized long getAvailableTokens() {
        refill();
        return (long) Math.max(0, tokens);
    }

    public synchronized long getSecondsUntilNextToken() {
        refill();
        if (tokens >= 1) {
            return 0;
        }
        double tokensNeeded = 1.0 - tokens;
        long msNeeded = (long) Math.ceil(tokensNeeded / refillRatePerMs);
        return Math.max(1, TimeUnit.MILLISECONDS.toSeconds(msNeeded));
    }

    public int getCapacity() {
        return capacity;
    }

    private void refill() {
        long now = System.currentTimeMillis();
        long elapsed = now - lastRefillTimestamp;
        if (elapsed > 0) {
            tokens = Math.min(capacity, tokens + (elapsed * refillRatePerMs));
            lastRefillTimestamp = now;
        }
    }

    public synchronized long getLastAccessTimestamp() {
        return lastAccessTimestamp;
    }
}
