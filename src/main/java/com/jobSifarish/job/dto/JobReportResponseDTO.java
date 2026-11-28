package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

/**
 * DTO representing details of a job report.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Response details of a filed job report")
public class JobReportResponseDTO {

    @Schema(description = "Encrypted 36-char Report UUID")
    private String reportId;

    @Schema(description = "Explanation/reason provided by the reporter")
    private String comments;

    @Schema(description = "Epoch timestamp when the report was submitted")
    private Long reportedTime;

    // Reporter Information
    @Schema(description = "Masked ID of user who filed the report")
    private String reportedByUserId;

    @Schema(description = "Full name of reporter")
    private String reportedByUserName;

    @Schema(description = "Email of reporter (visible only to System Administrators)")
    private String reportedByUserEmail;

    // Job Posting Information
    @Schema(description = "Encrypted 36-char Job UUID")
    private String jobId;

    @Schema(description = "Job title of reported posting")
    private String jobTitle;

    @Schema(description = "Company name of reported posting")
    private String companyName;

    @Schema(description = "Location of reported job")
    private String location;

    @Schema(description = "Current lifecycle status of the job")
    private String jobStatus;
}
