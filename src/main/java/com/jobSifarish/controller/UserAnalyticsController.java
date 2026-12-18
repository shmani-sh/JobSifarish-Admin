package com.jobSifarish.controller;

import com.jobSifarish.analytics.UserAnalyticsService;
import com.jobSifarish.analytics.UserCsvExporter;
import com.jobSifarish.analytics.UserFilter;
import com.jobSifarish.analytics.dto.*;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.PaymentCsvExporter;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.security.annotation.admin.IsAnyStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * User analytics: counts by activity and type, new sign-ups, time spent on the site, a platform overview of any
 * period, and the filtered user list as CSV. Periods take dates or date-times (Indian time).
 */
@RestController
@RequestMapping("/api/admin/analytics")
@RequiredArgsConstructor
@Tag(name = "Admin - User analytics", description = "Who joined, who is active, how long they stay, and what happened on the platform in any period")
public class UserAnalyticsController {

    private static final String PERIOD_HELP = "TODAY, YESTERDAY, WEEK, LAST_WEEK, MONTH, LAST_MONTH, YEAR, LAST_7_DAYS, "
            + "LAST_30_DAYS, ALL, CUSTOM. Giving from/to without a period means CUSTOM.";
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final UserAnalyticsService analytics;
    private final UserCsvExporter csvExporter;
    private final UserDAO userDAO;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService adminAuditService;

    // ---------------------------------------------------------------- overview

    @Operation(summary = "Platform overview of any period",
            description = "New users, active users and time on site, mentor requests and approvals, jobs and applications, sessions "
                    + "booked / completed / cancelled, reports, disputes, contact requests, testimonials, and (ADMIN and FINANCE only) "
                    + "payments received, refunded, paid out and earned. Default: this month.")
    @GetMapping("/overview")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<PlatformOverviewDTO>> overview(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "MONTH");
        boolean payments = currentAdmin.isAdmin() || currentAdmin.isFinance();
        return ResponseEntity.ok(ApiResponse.success("Platform overview", analytics.overview(p, payments)));
    }

    // ---------------------------------------------------------------- users

    @Operation(summary = "User counts",
            description = "How many users match the filters (same as GET /api/admin/platform-users): total, active / inactive / never "
                    + "returned (activeWithinDays, default 30), blocked, deleted, mentors / learners, e-mail verified, Google, paid, "
                    + "booked a session, and membership length bands.")
    @GetMapping("/users/summary")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<UserCountsDTO>> userCounts(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String role,
            @Parameter(description = "ALL, ACTIVE, BLOCKED, REPORTED, DELETED (account status)") @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Boolean mentorVerified,
            @RequestParam(required = false) Boolean emailVerified,
            @ParameterObject UserFilter filter) {
        long now = System.currentTimeMillis();
        UserFilter.Resolved f = filter.resolve(now);
        return ResponseEntity.ok(ApiResponse.success("User counts",
                analytics.counts(UserAnalyticsService.users(query, role, status, mentorVerified, emailVerified, f), f, now)));
    }

    @Operation(summary = "New users (sign-ups)",
            description = "New users in the period as a chart (groupBy HOUR, DAY, WEEK, MONTH or YEAR), with how many verified "
                    + "their e-mail, used Google, became mentors, are active now or never came back, and the top states and cities. "
                    + "Default: last 30 days by day.")
    @GetMapping("/users/signups")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<SignupReportDTO>> signups(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = "HOUR, DAY (default), WEEK, MONTH, YEAR") @RequestParam(required = false) String groupBy) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "LAST_30_DAYS");
        return ResponseEntity.ok(ApiResponse.success("New users", analytics.signups(p, groupBy, System.currentTimeMillis())));
    }

    @Operation(summary = "Download users as CSV (ADMIN)",
            description = "The filtered user list (same filters as GET /api/admin/platform-users) with joined date, membership length, "
                    + "last active, activity and minutes on site in the last activeWithinDays days. Up to 50,000 rows. Audited.")
    @GetMapping("/users/export.csv")
    @IsAdmin
    @Transactional
    public ResponseEntity<byte[]> exportUsers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String role,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Boolean mentorVerified,
            @RequestParam(required = false) Boolean emailVerified,
            @ParameterObject UserFilter filter) {
        long now = System.currentTimeMillis();
        UserFilter.Resolved f = filter.resolve(now);
        PaymentCsvExporter.CsvFile file = csvExporter.users(
                UserAnalyticsService.users(query, role, status, mentorVerified, emailVerified, f), f, now);
        adminAuditService.record("USER_REPORT_EXPORTED", AuditTarget.USER, "CSV_USERS", null,
                AdminAuditService.snapshot("rows", file.rows(), "query", query, "role", role, "status", status,
                        "mentorVerified", mentorVerified, "emailVerified", emailVerified, "filter", filter.toString()),
                "CSV download: " + file.fileName());
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }

    // ---------------------------------------------------------------- time on site

    @Operation(summary = "Time on site, whole platform",
            description = "Minutes spent on the site and how many different users came, as a chart (groupBy DAY, WEEK, MONTH, YEAR). "
                    + "Counted per day (Indian time); a range with a time is widened to whole days. Data exists from the day tracking "
                    + "went live. Default: last 30 days.")
    @GetMapping("/usage")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<UsageReportDTO>> usage(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = "DAY (default), WEEK, MONTH, YEAR") @RequestParam(required = false) String groupBy) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "LAST_30_DAYS");
        return ResponseEntity.ok(ApiResponse.success("Time on site", analytics.usage(p, groupBy, null)));
    }

    @Operation(summary = "Users by time on site",
            description = "Users ranked by time on site in the period. sortBy: MINUTES (default), DAYS, AVG_PER_DAY, LAST_ACTIVE (most first). "
                    + "query searches name and e-mail. Default: last 30 days.")
    @GetMapping("/usage/users")
    @IsSupport
    public ResponseEntity<ApiResponse<List<UserUsageRowDTO>>> usageByUser(
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "LAST_30_DAYS");
        return ResponseEntity.ok(ApiResponse.page("Users by time on site",
                analytics.topUsers(p, sortBy, query, pageNo, noOfRecords, System.currentTimeMillis())));
    }

    @Operation(summary = "One user's time on site",
            description = "Minutes per day / week / month for one user, with totals. Default: last 30 days.")
    @GetMapping("/users/{userId}/usage")
    @IsSupport
    public ResponseEntity<ApiResponse<UsageReportDTO>> userUsage(
            @Parameter(description = "User id from the admin API (encoded or numeric) or e-mail") @PathVariable String userId,
            @Parameter(description = PERIOD_HELP) @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = "DAY (default), WEEK, MONTH, YEAR") @RequestParam(required = false) String groupBy) {
        ReportPeriod p = ReportPeriod.resolve(period, from, to, "LAST_30_DAYS");
        return ResponseEntity.ok(ApiResponse.success("Time on site", analytics.usage(p, groupBy, user(userId))));
    }

    private UserDO user(String identifier) {
        String clean = identifier == null ? "" : identifier.trim();
        UserDO user = null;
        if (clean.contains("@")) {
            user = userDAO.findByEmailAddress(clean);
        } else if (!clean.isEmpty()) {
            Long id = HashIdUtil.decodeOrParse(clean);
            if (id != null) user = userDAO.findById(id).orElse(null);
        }
        if (user == null) throw BusinessException.notFound("User not found: " + identifier);
        return user;
    }
}
