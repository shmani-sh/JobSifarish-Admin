package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobReportItemDTO {
    private String jobReportId;
    private String jobId;
    private String jobTitle;
    private String companyName;
    private String jobStatus;
    private String postedByUserId;
    private String postedByName;
    private String postedByEmail;
    private String reportedByUserId;
    private String reportedByName;
    private String reportedByEmail;
    private String comments;
    private Long reportedTime;
    private String status;
    private String resolutionAction;
    private String resolutionRemarks;
    private String resolvedBy;
    private Long resolvedTime;
}
