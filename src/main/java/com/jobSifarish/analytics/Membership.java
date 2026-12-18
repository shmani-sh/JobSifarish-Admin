package com.jobSifarish.analytics;

import com.jobSifarish.payment.report.ReportPeriod;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;

/** How long someone has been a member, and how long since they were last seen. */
public final class Membership {

    private Membership() {
    }

    /** Last-active time, or the last login when no activity was recorded yet. */
    public static Long lastSeen(Long lastActiveAt, Long lastLoginAt) {
        return lastActiveAt != null ? lastActiveAt : lastLoginAt;
    }

    /** Whole days since {@code at}; null when unknown. */
    public static Long daysSince(Long at, long now) {
        return at == null ? null : Math.max(0, (now - at) / UserFilter.DAY_MS);
    }

    /** e.g. "1 year 2 months", "3 months 5 days", "12 days", "today". */
    public static String text(Long joinedAt, long now) {
        if (joinedAt == null) return null;
        LocalDate from = Instant.ofEpochMilli(joinedAt).atZone(ReportPeriod.IST).toLocalDate();
        LocalDate to = Instant.ofEpochMilli(now).atZone(ReportPeriod.IST).toLocalDate();
        if (!to.isAfter(from)) return "today";
        Period p = Period.between(from, to);
        if (p.getYears() > 0) return plural(p.getYears(), "year") + (p.getMonths() > 0 ? " " + plural(p.getMonths(), "month") : "");
        if (p.getMonths() > 0) return plural(p.getMonths(), "month") + (p.getDays() > 0 ? " " + plural(p.getDays(), "day") : "");
        return plural(p.getDays(), "day");
    }

    private static String plural(int n, String unit) {
        return n + " " + unit + (n == 1 ? "" : "s");
    }
}
