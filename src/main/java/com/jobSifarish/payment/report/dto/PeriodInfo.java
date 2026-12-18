package com.jobSifarish.payment.report.dto;

import com.jobSifarish.payment.report.ReportPeriod;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

/**
 * The range a report covers (IST, both ends included). {@code from} is null for period ALL. Ends are dates
 * (yyyy-MM-dd) for whole days, or date-times (yyyy-MM-ddTHH:mm) when the range was asked with a time.
 */
@Schema(description = "Report range in IST, both ends included: dates for whole days, yyyy-MM-ddTHH:mm when a time was given; 'from' is empty for ALL")
public record PeriodInfo(String period, String from, String to) {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm").withZone(ReportPeriod.IST);

    public static PeriodInfo of(ReportPeriod p) {
        if (p.hasTime()) {
            return new PeriodInfo(p.name(), p.fromDate() == null ? null : MINUTE.format(Instant.ofEpochMilli(p.fromMillis())),
                    MINUTE.format(Instant.ofEpochMilli(p.toMillis())));
        }
        return new PeriodInfo(p.name(), p.fromDate() == null ? null : p.fromDate().toString(), p.toDate().toString());
    }
}
