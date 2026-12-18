package com.jobSifarish.payment;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.PaymentCsvExporterAccess;
import com.jobSifarish.payment.report.ReportPeriodAccess;
import com.jobSifarish.payment.report.ReportPeriod;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentReportUnitTest {

    /** Thursday 18 Dec 2026. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    private static ReportPeriod period(String name, LocalDate from, LocalDate to) {
        return ReportPeriodAccess.resolve(name, from, to, "MONTH", TODAY);
    }

    @Test
    void namedPeriods_coverTheRightDays() {
        assertThat(period("TODAY", null, null).fromDate()).isEqualTo(TODAY);
        assertThat(period("YESTERDAY", null, null).toDate()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(period("WEEK", null, null).fromDate()).isEqualTo(LocalDate.of(2026, 12, 14)); // Monday
        ReportPeriod lastWeek = period("last_week", null, null);
        assertThat(lastWeek.fromDate()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(lastWeek.toDate()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(period("MONTH", null, null).fromDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        ReportPeriod lastMonth = period("LAST_MONTH", null, null);
        assertThat(lastMonth.fromDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(lastMonth.toDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(period("YEAR", null, null).fromDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(period("LAST_7_DAYS", null, null).fromDate()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(period("LAST_30_DAYS", null, null).fromDate()).isEqualTo(LocalDate.of(2026, 11, 19));
        ReportPeriod all = period("ALL", null, null);
        assertThat(all.isAllTime()).isTrue();
        assertThat(all.fromMillis()).isZero();
    }

    @Test
    void defaultAndCustomPeriods() {
        assertThat(period(null, null, null).name()).isEqualTo("MONTH");
        ReportPeriod custom = period(null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        assertThat(custom.name()).isEqualTo("CUSTOM");
        // whole days in IST: 1 Dec 00:00 IST to 15 Dec 23:59:59.999 IST
        assertThat(custom.fromMillis()).isEqualTo(LocalDate.of(2026, 12, 1).atStartOfDay(ReportPeriod.IST).toInstant().toEpochMilli());
        assertThat(custom.toMillis()).isEqualTo(LocalDate.of(2026, 12, 16).atStartOfDay(ReportPeriod.IST).toInstant().toEpochMilli() - 1);
        assertThat(custom.contains(custom.toMillis())).isTrue();
        assertThat(custom.contains(custom.toMillis() + 1)).isFalse();
    }

    @Test
    void badPeriods_areRejected() {
        assertThatThrownBy(() -> period("FORTNIGHT", null, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> period("CUSTOM", LocalDate.of(2026, 12, 1), null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> period(null, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("'to' must not be before 'from'");
    }

    @Test
    void csvCells_areQuotedAndFormulasDisarmed() {
        assertThat(PaymentCsvExporterAccess.cell("Asha Verma")).isEqualTo("Asha Verma");
        assertThat(PaymentCsvExporterAccess.cell("Verma, Asha")).isEqualTo("\"Verma, Asha\"");
        assertThat(PaymentCsvExporterAccess.cell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(PaymentCsvExporterAccess.cell("=HYPERLINK(\"x\")")).startsWith("\"'=HYPERLINK");
        assertThat(PaymentCsvExporterAccess.cell("+91 99999")).isEqualTo("'+91 99999");
        assertThat(PaymentCsvExporterAccess.cell("@cmd")).isEqualTo("'@cmd");
        assertThat(PaymentCsvExporterAccess.cell(null)).isEmpty();
    }
}
