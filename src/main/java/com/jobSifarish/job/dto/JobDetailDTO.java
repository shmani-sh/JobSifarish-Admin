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
@Schema(description = "Detailed Job dossier for admin review")
public class JobDetailDTO {

    private String jobId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String experience;
    private String description;
    private String roleAndResponsibility;
    private String status;
    private Long postDate;
    private String postedByUserId;
    private String postedByUserName;
    private String postedByUserEmail;
    private String companyLogoUrl;
    private List<String> skills;
    private List<String> jobTypes;
    private int applicationsCount;
    private int reportsCount;
    private String flaggedReason;
    private Long flaggedTime;
    private String flaggedBy;
}