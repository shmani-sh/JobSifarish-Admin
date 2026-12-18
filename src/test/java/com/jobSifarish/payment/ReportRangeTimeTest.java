package com.jobSifarish.payment;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.payment.report.ReportPeriodAccess;
import com.jobSifarish.payment.report.TimeBuckets;
import com.jobSifarish.payment.report.dto.PeriodInfo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Report ranges with a time of day, and chart points. */
class ReportRangeTimeTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    private static long at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(ReportPeriod.IST).toInstant().toEpochMilli();
    }

    private static ReportPeriod range(String from, String to) {
        return ReportPeriodAccess.resolveText(null, from, to, "MONTH", TODAY);
    }

    @Test
    void timesAreExact_andTheEndCoversItsWholeMinute() {
        ReportPeriod p = range("2026-12-01T10:30", "2026-12-02 18:45");
        assertEquals("CUSTOM", p.name());
        assertEquals(at(1, 10, 30), p.fromMillis());
        assertEquals(at(2, 18, 45) + 59_999, p.toMillis());
        assertTrue(p.hasTime());
        assertEquals(new PeriodInfo("CUSTOM", "2026-12-01T10:30", "2026-12-02T18:45"), PeriodInfo.of(p));

        ReportPeriod mixed = range("2026-12-01T10:30", "2026-12-01");
        assertEquals(ReportPeriod.endOf(LocalDate.of(2026, 12, 1)), mixed.toMillis());

        ReportPeriod days = range("2026-12-01", "2026-12-02");
        assertFalse(days.hasTime());
        assertEquals(new PeriodInfo("CUSTOM", "2026-12-01", "2026-12-02"), PeriodInfo.of(days));
    }

    @Test
    void badOrBackwardsTimes_areRejected_andNamedPeriodsIgnoreThem() {
        assertThrows(BusinessException.class, () -> range("2026-12-01T25:00", "2026-12-02"));
        assertThrows(BusinessException.class, () -> range("2026-12-01T10:00", "2026-12-01T09:59"));
        assertEquals(ReportPeriod.startOf(TODAY), ReportPeriodAccess.resolveText("TODAY", "2026-12-01T10:00", null, "MONTH", TODAY).fromMillis());
    }

    @Test
    void chartPoints_areCutToTheRange() {
        List<TimeBuckets.Bucket> hours = TimeBuckets.of(TimeBuckets.GroupBy.HOUR, at(1, 10, 30), at(1, 12, 15));
        assertEquals(3, hours.size());
        assertEquals("2026-12-01 10:00", hours.get(0).label());
        assertEquals("2026-12-01T10:30", hours.get(0).from());
        assertEquals("2026-12-01T12:15", hours.get(2).to());
        assertEquals(1, TimeBuckets.indexOf(hours, at(1, 11, 59)));
        assertEquals(-1, TimeBuckets.indexOf(hours, at(1, 10, 0)));

        List<TimeBuckets.Bucket> weeks = TimeBuckets.of(TimeBuckets.GroupBy.WEEK,
                ReportPeriod.startOf(LocalDate.of(2026, 12, 2)), ReportPeriod.endOf(LocalDate.of(2026, 12, 18)));
        assertEquals(3, weeks.size());
        assertEquals("2026-11-30 to 2026-12-06", weeks.get(0).label());
        assertEquals("2026-12-02", weeks.get(0).from());
        assertEquals("2026-12-18", weeks.get(2).to());

        assertThrows(BusinessException.class, () -> TimeBuckets.of(TimeBuckets.GroupBy.HOUR,
                ReportPeriod.startOf(LocalDate.of(2026, 1, 1)), ReportPeriod.endOf(TODAY)));
        assertThrows(BusinessException.class, () -> TimeBuckets.parse("MINUTE"));
    }
}
