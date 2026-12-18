package com.jobSifarish.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact money arithmetic. The shared tables store amounts as double precision (owned by the user app),
 * so values are converted to BigDecimal for every calculation and rounded once, half-up, to paise.
 * This removes floating-point drift such as 0.1 + 0.2 = 0.30000000000000004.
 */
public final class Money {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    public static BigDecimal of(Double amount) {
        return amount == null ? BigDecimal.ZERO : BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    public static double round(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Rupees to paise (gateway amounts in paise are integers in the smallest currency unit). */
    public static long toPaise(Double amount) {
        return of(amount).multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public static double fromPaise(long paise) {
        return BigDecimal.valueOf(paise).divide(HUNDRED, 2, RoundingMode.HALF_UP).doubleValue();
    }

    public static double commission(Double gross, Double percentage) {
        BigDecimal pct = percentage == null ? BigDecimal.ZERO : BigDecimal.valueOf(percentage);
        return of(gross).multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP).doubleValue();
    }

    public static double subtract(Double a, Double b) {
        return of(a).subtract(of(b)).max(BigDecimal.ZERO).doubleValue();
    }

    public static double sum(double a, double b) {
        return BigDecimal.valueOf(a).add(BigDecimal.valueOf(b)).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
