package com.jobSifarish.dto.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "User and Mentor dashboard metrics, live counts, session stats, and earnings breakdown")
public class DashboardCountsResponse {

    @Schema(description = "Total number of accepted connections", example = "42")
    private int totalConnections;

    @Schema(description = "Pending connection requests awaiting response", example = "3")
    private int pendingConnectionRequests;

    @Schema(description = "Number of unread chat messages", example = "5")
    private int unreadMessages;

    @Schema(description = "Number of unread notifications", example = "2")
    private int unreadNotifications;

    @Schema(description = "Total jobs applied by this user", example = "8")
    private int appliedJobsCount;

    // Session Metrics (for Mentors)
    @Schema(description = "Total live mentorship sessions booked", example = "10")
    private Integer totalSession;

    @Schema(description = "Completed mentorship sessions", example = "7")
    private Integer completedSession;

    @Schema(description = "Pending upcoming confirmed mentorship sessions", example = "3")
    private Integer pendingSession;

    // Earnings Metrics (for Mentors)
    @Schema(description = "Total net earnings (received + in-process)", example = "7200.0")
    private Double totalEarning;

    @Schema(description = "Funds held in escrow for upcoming confirmed sessions", example = "1500.0")
    private Double pendingAmount;

    @Schema(description = "Net earnings disbursed to mentor account", example = "5400.0")
    private Double recievedAmount;

    @Schema(description = "Alias for recievedAmount", example = "5400.0")
    private Double receivedAmount;

    @Schema(description = "Net earnings currently processing in 3-day hold window after session completion", example = "1800.0")
    private Double processingAmount;
}
