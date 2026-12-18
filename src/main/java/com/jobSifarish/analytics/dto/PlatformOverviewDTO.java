package com.jobSifarish.analytics.dto;

import com.jobSifarish.payment.report.dto.PaymentSummaryReportDTO;
import com.jobSifarish.payment.report.dto.PeriodInfo;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "What happened on the platform in the period, users to payments")
public record PlatformOverviewDTO(
        PeriodInfo period,
        Users users,
        Jobs jobs,
        Sessions sessions,
        Safety safety,
        @Schema(description = "ADMIN and FINANCE only; empty for other roles") PaymentSummaryReportDTO payments) {

    public record Users(
            long newUsers,
            @Schema(description = "Different users who used the site (from time tracking; counted per day)") long activeUsers,
            long minutesOnSite,
            String timeOnSite,
            long mentorRequests,
            long mentorsApproved) {
    }

    public record Jobs(long jobsPosted, long applications) {
    }

    public record Sessions(
            @Schema(description = "Session requests created") long booked,
            @Schema(description = "Completed sessions scheduled in the period") long completed,
            long cancelled) {
    }

    public record Safety(long userReports, long jobReports, long paymentDisputes, long contactRequests, long testimonials) {
    }
}
