package com.jobSifarish.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportSummaryDTO {
    private String reportId;
    private String reporterUserId;
    private String reporterName;
    private String reporterEmail;
    private String reportedUserId;
    private String reportedUserName;
    private String reportedUserEmail;
    private Long liveSessionId;
    private String reportType;
    private String reportComment;
    private Long reportTime;
    private String status;
    private String resolutionAction;
    private Long resolvedTime;
}
