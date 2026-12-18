package com.jobSifarish.analytics.dto;

import com.jobSifarish.payment.report.dto.PeriodInfo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Time spent on the site. Counted per day (Indian time); a range with a time is widened to whole days. Data starts on the day tracking went live.")
public record UsageReportDTO(
        PeriodInfo period,
        String groupBy,
        @Schema(description = "Set for a single user's report") String userId,
        long totalMinutes,
        String totalTime,
        @Schema(description = "Different users who used the site in the period") long activeUsers,
        @Schema(description = "User-days with any use") long activeUserDays,
        @Schema(description = "totalMinutes / activeUsers") double avgMinutesPerUser,
        @Schema(description = "totalMinutes / activeUserDays: average time per user on a day they came") double avgMinutesPerActiveDay,
        List<Bucket> buckets) {

    public record Bucket(String label, String from, String to, long minutes, String time,
                         @Schema(description = "Different users in this point") long activeUsers) {
    }
}
