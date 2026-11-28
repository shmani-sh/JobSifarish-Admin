package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Job summary item for admin console")
public class JobSummaryDTO {

    private String jobId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String experience;
    private String status; // ACTIVE, FLAGGED, SUSPENDED, CLOSED, DELETED
    private Long postDate;
    private String postedByUserId;
    private String postedByUserName;
    private String postedByUserEmail;
    private int applicationsCount;
    private int reportsCount;
    private List<String> skills;
    private String flaggedReason;
}