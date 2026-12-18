package com.jobSifarish.payment.report;

import com.jobSifarish.exception.BusinessException;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Splits a time range into chart points (hours, days, Monday-to-Sunday weeks, months or years, Indian time).
 * The first and last points are cut to the range, so a range that starts at 10:30 starts its first point there.
 */
public final class TimeBuckets {

    public enum GroupBy { HOUR, DAY, WEEK, MONTH, YEAR }

    /** One chart point: label for the axis, and its range as text and as epoch milliseconds (both ends included). */
    public record Bucket(String label, String from, String to, long fromMillis, long toMillis) {
    }

    public static final int MAX_BUCKETS = 400;
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter HOUR_LABEL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00");

    private TimeBuckets() {
    }

    public static GroupBy parse(String value) {
        if (value == null || value.isBlank()) return GroupBy.DAY;
        try {
            return GroupBy.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid groupBy '" + value + "'. Allowed: HOUR, DAY, WEEK, MONTH, YEAR");
        }
    }

    public static List<Bucket> of(GroupBy group, long fromMillis, long toMillis) {
        List<Bucket> out = new ArrayList<>();
        ZonedDateTime cursor = align(group, Instant.ofEpochMilli(fromMillis).atZone(ReportPeriod.IST));
        while (cursor.toInstant().toEpochMilli() <= toMillis) {
            ZonedDateTime next = switch (group) {
                case HOUR -> cursor.plusHours(1);
                case DAY -> cursor.plusDays(1);
                case WEEK -> cursor.plusWeeks(1);
                case MONTH -> cursor.plusMonths(1);
                case YEAR -> cursor.plusYears(1);
            };
            long start = Math.max(cursor.toInstant().toEpochMilli(), fromMillis);
            long end = Math.min(next.toInstant().toEpochMilli() - 1, toMillis);
            out.add(new Bucket(label(group, cursor, next.minusDays(1)), text(group, start, false), text(group, end, true), start, end));
            if (out.size() > MAX_BUCKETS) {
                throw BusinessException.badRequest("Too many points for groupBy=" + group + " (more than " + MAX_BUCKETS
                        + "). Choose a shorter period or a bigger group (" + (group == GroupBy.HOUR ? "DAY, " : "") + "WEEK, MONTH, YEAR).");
            }
            cursor = next;
        }
        return out;
    }

    /** Index of the point holding {@code at}, or -1. */
    public static int indexOf(List<Bucket> buckets, Long at) {
        if (at == null || buckets.isEmpty()) return -1;
        int lo = 0, hi = buckets.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            Bucket b = buckets.get(mid);
            if (at < b.fromMillis()) hi = mid - 1;
            else if (at > b.toMillis()) lo = mid + 1;
            else return mid;
        }
        return -1;
    }

    private static ZonedDateTime align(GroupBy group, ZonedDateTime t) {
        return switch (group) {
            case HOUR -> t.truncatedTo(ChronoUnit.HOURS);
            case DAY -> t.truncatedTo(ChronoUnit.DAYS);
            case WEEK -> t.truncatedTo(ChronoUnit.DAYS).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> t.truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1);
            case YEAR -> t.truncatedTo(ChronoUnit.DAYS).withDayOfYear(1);
        };
    }

    private static String label(GroupBy group, ZonedDateTime start, ZonedDateTime lastDay) {
        return switch (group) {
            case HOUR -> HOUR_LABEL.format(start);
            case DAY -> start.toLocalDate().toString();
            case WEEK -> start.toLocalDate() + " to " + lastDay.toLocalDate();
            case MONTH -> start.getYear() + "-" + String.format("%02d", start.getMonthValue());
            case YEAR -> String.valueOf(start.getYear());
        };
    }

    /** A date for whole-day ends, a date-time when the end falls inside a day or the chart is hourly. */
    private static String text(GroupBy group, long millis, boolean end) {
        ZonedDateTime t = Instant.ofEpochMilli(millis).atZone(ReportPeriod.IST);
        long dayStart = ReportPeriod.startOf(t.toLocalDate());
        boolean wholeDay = end ? millis == ReportPeriod.endOf(t.toLocalDate()) : millis == dayStart;
        return group != GroupBy.HOUR && wholeDay ? t.toLocalDate().toString() : MINUTE.format(t);
    }
}
