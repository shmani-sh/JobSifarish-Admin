package com.jobSifarish.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Platform 360° KPI Overview Metrics for Administrator Dashboard")
public class PlatformMetricsDTO {

    // User Metrics
    @Schema(description = "Total registered platform users", example = "1250")
    private long totalUsers;

    @Schema(description = "Active accounts", example = "1180")
    private long activeUsers;

    @Schema(description = "Verified mentors available for live sessions", example = "45")
    private long verifiedMentors;

    @Schema(description = "Pending mentor applications awaiting admin review", example = "8")
    private long pendingMentorApprovals;

    @Schema(description = "Suspended or blocked user accounts", example = "12")
    private long blockedUsers;

    // Job Metrics
    @Schema(description = "Total jobs posted across the platform", example = "320")
    private long totalJobs;

    @Schema(description = "Active open job vacancies", example = "210")
    private long activeJobs;

    @Schema(description = "Total job applications submitted by candidates", example = "1540")
    private long totalApplications;

    // Consultation & Mentorship Session Metrics
    @Schema(description = "Total scheduled mentorship sessions", example = "180")
    private long totalSessions;

    @Schema(description = "Successfully completed consultation meetings", example = "142")
    private long completedSessions;

    @Schema(description = "Cancelled sessions", example = "15")
    private long cancelledSessions;

    // Moderation & Governance Metrics
    @Schema(description = "Active user reports / disputes pending review", example = "4")
    private long pendingReports;

    @Schema(description = "Total disputes resolved by admin", example = "28")
    private long resolvedReports;

    // Financial Metrics
    @Schema(description = "Total gross transaction volume in INR", example = "152000.0")
    private Double grossTransactionVolume;

    @Schema(description = "Funds held safely in escrow", example = "24000.0")
    private Double fundsInEscrow;

    @Schema(description = "Total disbursed payouts to mentors", example = "115000.0")
    private Double totalDisbursedPayouts;

    @Schema(description = "Platform revenue earned through commissions", example = "13000.0")
    private Double platformRevenue;

    @Schema(description = "Open items in the dispute queue per source")
    private DisputeCountsDTO openDisputes;

    @Schema(description = "Total pending mentor dues owed to platform (admin only)")
    private Double totalMentorPendingDues;

    @Schema(description = "Number of mentors with outstanding pending dues (admin only)")
    private Long mentorsWithPendingDues;
}