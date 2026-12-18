package com.jobSifarish.payment.report;

/** Test access to the CSV cell writer. */
public final class PaymentCsvExporterAccess {
    private PaymentCsvExporterAccess() {
    }

    public static String cell(String value) {
        return PaymentCsvExporter.cell(value);
    }
}
