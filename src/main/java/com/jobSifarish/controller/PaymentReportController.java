package com.jobSifarish.controller;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.AdminPaymentItemDTO;
import com.jobSifarish.payment.report.PaymentCsvExporter;
import com.jobSifarish.payment.report.PaymentOutcome;
import com.jobSifarish.payment.report.PaymentReportService;
import com.jobSifarish.payment.report.PaymentReportService.Person;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.payment.report.dto.EarningsTrendDTO;
import com.jobSifarish.payment.report.dto.LearnerSpendRowDTO;
import com.jobSifarish.payment.report.dto.MentorEarningsRowDTO;
import com.jobSifarish.payment.report.dto.PaymentSummaryReportDTO;
import com.jobSifarish.payment.report.dto.PersonPaymentReportDTO;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.security.annotation.finance.IsFinance;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import com.jobSifarish.util.HashIdUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Payment reports and CSV downloads. ADMIN and FINANCE only. Read-only: nothing here changes data.
 *
 * <p>Every report takes a period ({@code TODAY, WEEK, MONTH, YEAR, ALL...}) or {@code from}/{@code to}
 * (yyyy-MM-dd, IST, both days included), and an optional {@code outcome} filter (cancelled, refunded...).
 * Each figure counts on the day it happened: a payment on the day the learner paid, a refund on the day it
 * completed, a payout on the day an admin released it. The same reports exist for one mentor
 * ({@code /reports/mentors/{mentorUserId}/...}) and one learner ({@code /reports/learners/{learnerUserId}/...}).
 */
@RestController
@RequestMapping("/api/admin/payment")
@RequiredArgsConstructor
@IsFinance
@Tag(name = "Admin - Payment reports", description = "Totals by period, chart data, mentor-wise and learner-wise reports, one mentor or learner, CSV downloads; all filterable by outcome")
public class PaymentReportController {

    private static final String PERIOD_HELP = "One of " + ReportPeriod.ALLOWED + ". Giving from/to means CUSTOM.";
    private static final String OUTCOME_HELP = "Only payments with one of these outcomes (comma-separated or repeated): "
            + PaymentOutcome.ALLOWED + ". Empty = all.";
    private static final String GROUP_HELP = "DAY (default), WEEK, MONTH or YEAR";
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final String MENTOR = "MENTOR";
    private static final String LEARNER = "LEARNER";

    private final PaymentReportService reportService;
    private final PaymentCsvExporter csvExporter;
    private final PaymentAdminService paymentService;
    private final AdminAuditService adminAuditService;

    // ================================================================= whole platform

    @Operation(summary = "Payment totals for a period",
            description = "Received, refunded, paid to mentors, commission, cancellation fees, mentor penalties, gateway fees, "
                    + "and byOutcome (payments made in the period by what happened to them). Default: this month.")
    @GetMapping("/reports/summary")
    public ResponseEntity<ApiResponse<PaymentSummaryReportDTO>> summary(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        return ResponseEntity.ok(ApiResponse.success("Payment summary", reportService.summary(p, outcomes)));
    }

    @Operation(summary = "Chart data: totals per day, week, month or year",
            description = "One row per day / week (Monday to Sunday) / month / year, oldest first, zeros included. Default: this month by day. At most 400 rows.")
    @GetMapping("/reports/earnings")
    public ResponseEntity<ApiResponse<EarningsTrendDTO>> earnings(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = GROUP_HELP) @RequestParam(required = false) String groupBy,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        return ResponseEntity.ok(ApiResponse.success("Earnings chart data", reportService.trend(p, groupBy, outcomes)));
    }

    @Operation(summary = "Mentor-wise report",
            description = "Each mentor with activity in the period: paid sessions, what learners paid, refunds, commission, payouts released, "
                    + "and what is waiting now. Sort: LEARNERS_PAID (default), PAID_TO_MENTOR, COMMISSION, REFUNDED, AWAITING_PAYOUT, SESSIONS, NAME.")
    @GetMapping("/reports/mentors")
    public ResponseEntity<ApiResponse<List<MentorEarningsRowDTO>>> mentors(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @Parameter(description = "Name or email contains") @RequestParam(required = false) String query,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        return ResponseEntity.ok(ApiResponse.page("Mentor earnings",
                reportService.mentors(p, outcomes, query, sortBy, pageNo, noOfRecords)));
    }

    @Operation(summary = "Learner-wise report",
            description = "Each learner who paid or got a refund in the period. Sort: PAID (default), REFUNDED, NET_SPENT, PAYMENTS, CANCELLATIONS, NAME.")
    @GetMapping("/reports/learners")
    public ResponseEntity<ApiResponse<List<LearnerSpendRowDTO>>> learners(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @Parameter(description = "Name or email contains") @RequestParam(required = false) String query,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        return ResponseEntity.ok(ApiResponse.page("Learner payments",
                reportService.learners(p, outcomes, query, sortBy, pageNo, noOfRecords)));
    }

    @Operation(summary = "Download payments as CSV",
            description = "Payments made in the period (default: this month), with the same filters as GET /transactions, plus an Outcome column. "
                    + "Opens in Excel. At most 50,000 rows. Each download is recorded in the audit log.")
    @Transactional // the export and its audit entry together (the audit log requires a transaction)
    @GetMapping("/export/transactions.csv")
    public ResponseEntity<byte[]> exportTransactions(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String mentorUserId,
            @RequestParam(required = false) String learnerUserId,
            @RequestParam(required = false) String gateway) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        PaymentCriteria criteria = paymentService.transactionCriteria(escrowStatus, disputeStatus, query, p,
                PaymentReportService.userIdOf(mentorUserId, "mentorUserId"),
                PaymentReportService.userIdOf(learnerUserId, "learnerUserId"), gateway, outcomes);
        return transactionsCsv(p, criteria);
    }

    @Operation(summary = "Download mentor payouts as CSV",
            description = "Payouts released in the period (default: this month), optionally for one mentor. Includes the UTR / UPI reference "
                    + "and who released it; no bank or UPI numbers. Each download is recorded in the audit log.")
    @Transactional
    @GetMapping("/export/payouts.csv")
    public ResponseEntity<byte[]> exportPayouts(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(required = false) String mentorUserId) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        return payoutsCsv(p, PaymentReportService.userIdOf(mentorUserId, "mentorUserId"), outcomes);
    }

    // ================================================================= one mentor

    @Operation(summary = "One mentor: payment summary",
            description = "Totals and byOutcome for the period, money waiting now, and dues. Default period: ALL.")
    @GetMapping("/reports/mentors/{mentorUserId}")
    public ResponseEntity<ApiResponse<PersonPaymentReportDTO>> mentor(
            @PathVariable String mentorUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        return personSummary(MENTOR, mentorUserId, period, from, to, outcome);
    }

    @Operation(summary = "One mentor: chart data", description = "As /reports/earnings, for this mentor only. Default: this month by day.")
    @GetMapping("/reports/mentors/{mentorUserId}/earnings")
    public ResponseEntity<ApiResponse<EarningsTrendDTO>> mentorEarnings(
            @PathVariable String mentorUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = GROUP_HELP) @RequestParam(required = false) String groupBy,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        return personEarnings(MENTOR, mentorUserId, period, from, to, groupBy, outcome);
    }

    @Operation(summary = "One mentor: payments",
            description = "This mentor's payments, newest first, with the filters of GET /transactions. No period = all dates.")
    @GetMapping("/reports/mentors/{mentorUserId}/transactions")
    public ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> mentorTransactions(
            @PathVariable String mentorUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String gateway,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return personTransactions(MENTOR, mentorUserId, period, from, to, outcome, escrowStatus, disputeStatus, query,
                gateway, pageNo, noOfRecords);
    }

    @Operation(summary = "One mentor: download payments as CSV", description = "As /export/transactions.csv for this mentor. Default period: ALL.")
    @Transactional
    @GetMapping("/reports/mentors/{mentorUserId}/export/transactions.csv")
    public ResponseEntity<byte[]> mentorTransactionsCsv(
            @PathVariable String mentorUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String gateway) {
        return personTransactionsCsv(MENTOR, mentorUserId, period, from, to, outcome, escrowStatus, disputeStatus, gateway);
    }

    @Operation(summary = "One mentor: download payouts as CSV", description = "Payouts released to this mentor. Default period: ALL.")
    @Transactional
    @GetMapping("/reports/mentors/{mentorUserId}/export/payouts.csv")
    public ResponseEntity<byte[]> mentorPayoutsCsv(
            @PathVariable String mentorUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "ALL");
        Person mentor = reportService.person(MENTOR, mentorUserId);
        return payoutsCsv(p, mentor.user().getUserId(), outcomes);
    }

    // ================================================================= one learner

    @Operation(summary = "One learner: payment summary",
            description = "Totals and byOutcome for the period and money waiting now. Default period: ALL.")
    @GetMapping("/reports/learners/{learnerUserId}")
    public ResponseEntity<ApiResponse<PersonPaymentReportDTO>> learner(
            @PathVariable String learnerUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        return personSummary(LEARNER, learnerUserId, period, from, to, outcome);
    }

    @Operation(summary = "One learner: chart data", description = "As /reports/earnings, for this learner only. Default: this month by day.")
    @GetMapping("/reports/learners/{learnerUserId}/earnings")
    public ResponseEntity<ApiResponse<EarningsTrendDTO>> learnerEarnings(
            @PathVariable String learnerUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = GROUP_HELP) @RequestParam(required = false) String groupBy,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome) {
        return personEarnings(LEARNER, learnerUserId, period, from, to, groupBy, outcome);
    }

    @Operation(summary = "One learner: payments",
            description = "This learner's payments, newest first, with the filters of GET /transactions. No period = all dates.")
    @GetMapping("/reports/learners/{learnerUserId}/transactions")
    public ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> learnerTransactions(
            @PathVariable String learnerUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String gateway,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return personTransactions(LEARNER, learnerUserId, period, from, to, outcome, escrowStatus, disputeStatus, query,
                gateway, pageNo, noOfRecords);
    }

    @Operation(summary = "One learner: download payments as CSV", description = "As /export/transactions.csv for this learner. Default period: ALL.")
    @Transactional
    @GetMapping("/reports/learners/{learnerUserId}/export/transactions.csv")
    public ResponseEntity<byte[]> learnerTransactionsCsv(
            @PathVariable String learnerUserId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = OUTCOME_HELP) @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String gateway) {
        return personTransactionsCsv(LEARNER, learnerUserId, period, from, to, outcome, escrowStatus, disputeStatus, gateway);
    }

    // ================================================================= shared

    private ResponseEntity<ApiResponse<PersonPaymentReportDTO>> personSummary(String role, String id, String period,
                                                                              String from, String to, List<String> outcome) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "ALL");
        Person person = reportService.person(role, id);
        String what = MENTOR.equals(role) ? "Mentor payment summary" : "Learner payment summary";
        return ResponseEntity.ok(ApiResponse.success(what, reportService.personSummary(person, p, outcomes)));
    }

    private ResponseEntity<ApiResponse<EarningsTrendDTO>> personEarnings(String role, String id, String period, String from,
                                                                         String to, String groupBy, List<String> outcome) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        Person person = reportService.person(role, id);
        return ResponseEntity.ok(ApiResponse.success("Earnings chart data", reportService.trend(p, groupBy, outcomes, person)));
    }

    private ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> personTransactions(
            String role, String id, String period, String from, String to, List<String> outcome,
            String escrowStatus, String disputeStatus, String query, String gateway, int pageNo, int noOfRecords) {
        ReportPeriod dates = period == null && from == null && to == null ? null : ReportPeriod.resolve(period, from, to, "ALL");
        PaymentCriteria criteria = personCriteria(role, id, dates, outcome, escrowStatus, disputeStatus, query, gateway);
        return ResponseEntity.ok(ApiResponse.page("Payments retrieved", paymentService.listTransactions(criteria, pageNo, noOfRecords)));
    }

    private ResponseEntity<byte[]> personTransactionsCsv(String role, String id, String period, String from, String to,
                                                         List<String> outcome, String escrowStatus, String disputeStatus,
                                                         String gateway) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "ALL");
        PaymentCriteria criteria = personCriteria(role, id, p, outcome, escrowStatus, disputeStatus, null, gateway);
        return transactionsCsv(p, criteria);
    }

    /** The transaction filters for one person (404 when the user does not exist). {@code dates} null = any date. */
    private PaymentCriteria personCriteria(String role, String id, ReportPeriod dates, List<String> outcome,
                                           String escrowStatus, String disputeStatus, String query, String gateway) {
        Set<PaymentOutcome> outcomes = PaymentOutcome.parse(outcome);
        Long userId = reportService.person(role, id).user().getUserId();
        return paymentService.transactionCriteria(escrowStatus, disputeStatus, query, dates,
                MENTOR.equals(role) ? userId : null, LEARNER.equals(role) ? userId : null, gateway, outcomes);
    }

    private ResponseEntity<byte[]> transactionsCsv(ReportPeriod p, PaymentCriteria criteria) {
        PaymentCsvExporter.CsvFile file = csvExporter.transactions(p, criteria);
        audit("payments", p, file, "outcome", names(criteria.outcomes()), "escrowStatus", name(criteria.escrowStatus()),
                "disputeStatus", name(criteria.disputeStatus()), "query", criteria.keyword(),
                "mentorUserId", encoded(criteria.mentorUserId()), "learnerUserId", encoded(criteria.learnerUserId()),
                "gateway", criteria.gateway());
        return download(file);
    }

    private ResponseEntity<byte[]> payoutsCsv(ReportPeriod p, Long mentorUserId, Set<PaymentOutcome> outcomes) {
        PaymentCsvExporter.CsvFile file = csvExporter.payouts(p, mentorUserId, outcomes);
        audit("payouts", p, file, "outcome", names(outcomes), "mentorUserId", encoded(mentorUserId));
        return download(file);
    }

    private void audit(String report, ReportPeriod p, PaymentCsvExporter.CsvFile file, Object... filters) {
        adminAuditService.record("PAYMENT_REPORT_EXPORTED", AuditTarget.PAYMENT, "CSV_" + report.toUpperCase(),
                null,
                AdminAuditService.snapshot("report", report, "period", p.name(),
                        "from", p.fromDate() == null ? "start" : p.fromDate().toString(), "to", p.toDate().toString(),
                        "rows", file.rows(), "filters", AdminAuditService.snapshot(filters)),
                "CSV download: " + file.fileName());
    }

    private static List<String> names(Set<PaymentOutcome> outcomes) {
        return outcomes == null ? List.of() : outcomes.stream().sorted().map(Enum::name).toList();
    }

    private static String name(Enum<?> e) {
        return e == null ? null : e.name();
    }

    private static String encoded(Long userId) {
        return userId == null ? null : HashIdUtil.encode(userId);
    }

    private static ResponseEntity<byte[]> download(PaymentCsvExporter.CsvFile file) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }
}
