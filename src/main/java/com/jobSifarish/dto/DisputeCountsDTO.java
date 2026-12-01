package com.jobSifarish.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Open items in the dispute queue, per source. Replaces the untyped {@code Map<String, Long>} response. */
@Schema(description = "Open items in the dispute queue per source")
public record DisputeCountsDTO(
        @Schema(description = "Open reports raised against users", example = "4") long userReports,
        @Schema(description = "Open reports raised against job postings", example = "2") long jobReports,
        @Schema(description = "Session payments with an open dispute", example = "1") long sessionPayments) {

    @Schema(description = "Sum of all open items", example = "7")
    public long getTotal() {
        return userReports + jobReports + sessionPayments;
    }
}
