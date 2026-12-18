package com.jobSifarish.payment.report;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.specification.PaymentSpecifications;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSV files of payments and mentor payouts for a period, for the accountant. The files open in Excel (UTF-8
 * with a byte-order mark). Text that a spreadsheet could run as a formula is prefixed with an apostrophe.
 * No bank account or UPI numbers are included.
 */
@Service
@RequiredArgsConstructor
public class PaymentCsvExporter {

    /** Largest file one download may produce; ask for a shorter period beyond this. */
    static final int MAX_ROWS = 50_000;

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ReportPeriod.IST);

    private final PaymentDAO paymentDAO;

    public record CsvFile(String fileName, byte[] content, int rows) {
    }

    /** Payments made in the period that match the filters, oldest first. */
    @Transactional(readOnly = true)
    public CsvFile transactions(ReportPeriod period, PaymentCriteria criteria) {
        Specification<PaymentDO> spec = PaymentSpecifications.matching(criteria);
        List<PaymentDO> rows = load(spec, Sort.by(Sort.Direction.ASC, "paymentTime", "paymentId"));

        StringBuilder csv = new StringBuilder("\uFEFF");
        line(csv, "Payment ID", "Order ID", "Gateway payment ID", "Gateway", "Paid on (IST)",
                "Learner", "Learner email", "Mentor", "Mentor email",
                "Amount paid", "Gateway charge", "Session amount", "Commission", "Mentor share",
                "Payment status", "Escrow status", "Dispute status",
                "Refund amount", "Refund status", "Refund completed on (IST)",
                "Cancelled by", "Cancellation fee", "Payout released on (IST)", "Payout reference", "Outcome");
        for (PaymentDO p : rows) {
            Long refundAt = PaymentFigures.refundDoneAt(p);
            line(csv,
                    str(p.getPaymentId()), p.getOrderId(), p.getTransactionId(), p.getPaymentGateway(), when(p.getPaymentTime()),
                    name(p.getPaymentByUserDO()), email(p.getPaymentByUserDO()),
                    name(p.getPaymentReceivedUserDO()), email(p.getPaymentReceivedUserDO()),
                    money(p.getPaymentAmount()), money(p.getLearnerGatewayCharge()), money(p.getSessionBaseAmount()),
                    money(PaymentFigures.commission(p)), money(PaymentFigures.net(p)),
                    p.getPaymentStatus(), p.getPaymentReceivingStatus(), p.getDisputeStatus(),
                    refundAt != null ? money(PaymentFigures.refundAmount(p)) : "", p.getRefundStatus(), when(refundAt),
                    p.getCancelledByRole(), money(p.getPlatformCancellationFee()),
                    when(PaymentFigures.disbursedAt(p)), p.getPayoutTransactionId(), outcomeLabels(p));
        }
        return new CsvFile(fileName("payments", period), csv.toString().getBytes(StandardCharsets.UTF_8), rows.size());
    }

    /** Payouts released to mentors in the period, oldest first; optionally one mentor only. */
    @Transactional(readOnly = true)
    public CsvFile payouts(ReportPeriod period, Long mentorUserId, Set<PaymentOutcome> outcomes) {
        Specification<PaymentDO> spec = Specification.allOf(
                PaymentSpecifications.disbursedBetween(period.fromMillis(), period.toMillis()),
                PaymentSpecifications.mentor(mentorUserId),
                PaymentSpecifications.outcomes(outcomes));
        List<PaymentDO> rows = load(spec, Sort.by(Sort.Direction.ASC, "disbursedAt", "paymentId")).stream()
                .filter(p -> PaymentFigures.disbursedAt(p) != null)
                .toList();

        StringBuilder csv = new StringBuilder("\uFEFF");
        line(csv, "Payment ID", "Released on (IST)", "Mentor", "Mentor email", "Mentor share", "Commission",
                "Learner paid", "Learner", "Payout method", "Payout reference (UTR / UPI)", "Released by", "Remarks",
                "Order ID");
        for (PaymentDO p : rows) {
            line(csv,
                    str(p.getPaymentId()), when(p.getDisbursedAt()),
                    name(p.getPaymentReceivedUserDO()), email(p.getPaymentReceivedUserDO()),
                    money(PaymentFigures.net(p)), money(PaymentFigures.commission(p)), money(p.getPaymentAmount()),
                    name(p.getPaymentByUserDO()), p.getPayoutMethod(), p.getPayoutTransactionId(),
                    p.getPayoutApprovedBy(), p.getPayoutRemarks(), p.getOrderId());
        }
        return new CsvFile(fileName("payouts", period), csv.toString().getBytes(StandardCharsets.UTF_8), rows.size());
    }

    private List<PaymentDO> load(Specification<PaymentDO> spec, Sort sort) {
        long count = paymentDAO.count(spec);
        if (count > MAX_ROWS) {
            throw BusinessException.badRequest("This download would have " + count + " rows (the limit is " + MAX_ROWS
                    + "). Choose a shorter period.");
        }
        return paymentDAO.findAll(spec, sort);
    }

    private static String fileName(String what, ReportPeriod period) {
        String from = period.fromDate() == null ? "start" : period.fromDate().toString();
        return "jobsifarish-" + what + "_" + from + "_to_" + period.toDate() + ".csv";
    }

    // ---------------------------------------------------------------- CSV writing

    public static void line(StringBuilder csv, String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) csv.append(',');
            csv.append(cell(cells[i]));
        }
        csv.append("\r\n");
    }

    /** Quotes a cell when needed, and stops a spreadsheet from treating user text as a formula. */
    public static String cell(String value) {
        if (value == null || value.isEmpty()) return "";
        String v = value;
        char first = v.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            v = "'" + v;
        }
        if (v.indexOf(',') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
            v = '"' + v.replace("\"", "\"\"") + '"';
        }
        return v;
    }

    /** e.g. "Cancelled by learner; Refunded". */
    static String outcomeLabels(PaymentDO p) {
        return PaymentOutcome.of(p).stream().map(PaymentOutcome::label).collect(Collectors.joining("; "));
    }

    private static String money(Double amount) {
        return amount == null ? "" : String.format(Locale.ROOT, "%.2f", amount);
    }

    private static String when(Long millis) {
        return millis == null || millis <= 0 ? "" : WHEN.format(Instant.ofEpochMilli(millis));
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String name(UserDO u) {
        return u == null ? "" : u.getFullName();
    }

    private static String email(UserDO u) {
        return u == null ? "" : u.getEmailAddress();
    }
}
