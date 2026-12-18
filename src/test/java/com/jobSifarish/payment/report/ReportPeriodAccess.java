package com.jobSifarish.payment.report;

import java.time.LocalDate;

/** Test access to {@link ReportPeriod}'s resolver with a fixed "today". */
public final class ReportPeriodAccess {
    private ReportPeriodAccess() {
    }

    public static ReportPeriod resolve(String period, LocalDate from, LocalDate to, String defaultName, LocalDate today) {
        return ReportPeriod.resolve(period, from, to, defaultName, today);
    }

    public static ReportPeriod resolveText(String period, String from, String to, String defaultName, LocalDate today) {
        return ReportPeriod.resolve(period, from, to, defaultName, today);
    }
}
