package com.jobSifarish.payment.report;

import com.jobSifarish.exception.BusinessException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/**
 * A date range for reports, in Indian time (IST). Both ends are inclusive. Ends are whole days, unless a custom
 * {@code from} / {@code to} carries a time ({@code 2026-12-01T10:30}): then the range starts and ends at that minute.
 *
 * <ul>
 *   <li>{@code TODAY}, {@code YESTERDAY}</li>
 *   <li>{@code WEEK}: this week, Monday to today; {@code LAST_WEEK}: last Monday to Sunday</li>
 *   <li>{@code MONTH}: the 1st of this month to today; {@code LAST_MONTH}: the whole previous month</li>
 *   <li>{@code YEAR}: 1 January to today</li>
 *   <li>{@code LAST_7_DAYS}, {@code LAST_30_DAYS}: including today</li>
 *   <li>{@code ALL}: everything</li>
 *   <li>{@code CUSTOM}: {@code from} and {@code to}; giving {@code from}/{@code to} without a period also means custom</li>
 * </ul>
 */
public record ReportPeriod(String name, LocalDate fromDate, LocalDate toDate, long fromMillis, long toMillis) {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    public static final String FROM_HELP = "Start, Indian time: yyyy-MM-dd (whole day) or yyyy-MM-ddTHH:mm. Without 'period' means CUSTOM.";
    public static final String TO_HELP = "End, Indian time, included: yyyy-MM-dd (whole day) or yyyy-MM-ddTHH:mm (to the end of that minute).";

    public static final String ALLOWED = "TODAY, YESTERDAY, WEEK, LAST_WEEK, MONTH, LAST_MONTH, YEAR, "
            + "LAST_7_DAYS, LAST_30_DAYS, ALL, CUSTOM";

    /** True when an end of the range is not a day boundary (a custom range with a time). */
    public boolean hasTime() {
        return (fromDate != null && fromMillis != startOf(fromDate)) || toMillis != endOf(toDate);
    }

    /** True when the range has no start (period ALL). */
    public boolean isAllTime() {
        return fromDate == null;
    }

    public boolean contains(Long millis) {
        return millis != null && millis >= fromMillis && millis <= toMillis;
    }

    /**
     * Like {@link #resolve(String, LocalDate, LocalDate, String)}, but {@code from} / {@code to} may carry a time
     * (yyyy-MM-ddTHH:mm or yyyy-MM-ddTHH:mm:ss; a space instead of T is fine). Only a custom range uses them.
     */
    public static ReportPeriod resolve(String period, String from, String to, String defaultName) {
        return resolve(period, from, to, defaultName, LocalDate.now(IST));
    }

    static ReportPeriod resolve(String period, String from, String to, String defaultName, LocalDate today) {
        Moment start = Moment.parse(from, "from", false);
        Moment end = Moment.parse(to, "to", true);
        ReportPeriod p = resolve(period, start == null ? null : start.day(), end == null ? null : end.day(), defaultName, today);
        Long startAt = start == null ? null : start.millis();
        Long endAt = end == null ? null : end.millis();
        if (!"CUSTOM".equals(p.name()) || (startAt == null && endAt == null)) {
            return p;
        }
        long fromMs = startAt != null ? startAt : p.fromMillis();
        long toMs = endAt != null ? endAt : p.toMillis();
        if (toMs < fromMs) {
            throw BusinessException.badRequest("'to' must not be before 'from'");
        }
        return new ReportPeriod(p.name(), p.fromDate(), p.toDate(), fromMs, toMs);
    }

    /** Start of a from-value (yyyy-MM-dd = start of that day, or an exact date-time); null when blank. */
    public static Long startMillis(String text, String param) {
        Moment m = Moment.parse(text, param, false);
        return m == null ? null : m.millis() != null ? m.millis() : startOf(m.day());
    }

    /** End of a to-value (yyyy-MM-dd = end of that day, a date-time = end of that minute); null when blank. */
    public static Long endMillis(String text, String param) {
        Moment m = Moment.parse(text, param, true);
        return m == null ? null : m.millis() != null ? m.millis() : endOf(m.day());
    }

    /** A parsed from/to: the day, and the exact moment when a time was given. */
    private record Moment(LocalDate day, Long millis) {
        static Moment parse(String text, String param, boolean end) {
            if (text == null || text.isBlank()) return null;
            String t = text.trim().replace(' ', 'T');
            try {
                if (!t.contains("T")) return new Moment(LocalDate.parse(t), null);
                LocalDateTime at = LocalDateTime.parse(t);
                long ms = at.atZone(IST).toInstant().toEpochMilli();
                if (end) ms += t.length() > 16 ? 999 : 59_999; // to the end of that second / minute
                return new Moment(at.toLocalDate(), ms);
            } catch (java.time.format.DateTimeParseException e) {
                throw BusinessException.badRequest("Invalid '" + param + "' '" + text + "'. Use yyyy-MM-dd or yyyy-MM-ddTHH:mm (Indian time)");
            }
        }
    }

    /** The same period, defaulting to {@code defaultName} when nothing was asked for. */
    public static ReportPeriod resolve(String period, LocalDate from, LocalDate to, String defaultName) {
        return resolve(period, from, to, defaultName, LocalDate.now(IST));
    }

    static ReportPeriod resolve(String period, LocalDate from, LocalDate to, String defaultName, LocalDate today) {
        String name = period == null || period.isBlank()
                ? (from != null || to != null ? "CUSTOM" : defaultName)
                : period.trim().toUpperCase(Locale.ROOT);
        return switch (name) {
            case "TODAY" -> days(name, today, today);
            case "YESTERDAY" -> days(name, today.minusDays(1), today.minusDays(1));
            case "WEEK" -> days(name, today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today);
            case "LAST_WEEK" -> {
                LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
                yield days(name, monday, monday.plusDays(6));
            }
            case "MONTH" -> days(name, today.withDayOfMonth(1), today);
            case "LAST_MONTH" -> {
                LocalDate first = today.withDayOfMonth(1).minusMonths(1);
                yield days(name, first, first.with(TemporalAdjusters.lastDayOfMonth()));
            }
            case "YEAR" -> days(name, today.withDayOfYear(1), today);
            case "LAST_7_DAYS" -> days(name, today.minusDays(6), today);
            case "LAST_30_DAYS" -> days(name, today.minusDays(29), today);
            case "ALL" -> new ReportPeriod(name, null, today, 0L, endOf(today));
            case "CUSTOM" -> {
                if (from == null || to == null) {
                    throw BusinessException.badRequest("A custom period needs both 'from' and 'to' (yyyy-MM-dd)");
                }
                if (to.isBefore(from)) {
                    throw BusinessException.badRequest("'to' must not be before 'from'");
                }
                yield days(name, from, to);
            }
            default -> throw BusinessException.badRequest("Invalid period '" + period + "'. Allowed: " + ALLOWED);
        };
    }

    private static ReportPeriod days(String name, LocalDate from, LocalDate to) {
        return new ReportPeriod(name, from, to, startOf(from), endOf(to));
    }

    public static long startOf(LocalDate day) {
        return day.atStartOfDay(IST).toInstant().toEpochMilli();
    }

    public static long endOf(LocalDate day) {
        return day.plusDays(1).atStartOfDay(IST).toInstant().toEpochMilli() - 1;
    }
}
