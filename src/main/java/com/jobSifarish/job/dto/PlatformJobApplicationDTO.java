package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Platform-wide job application item for admin inspection")
public class PlatformJobApplicationDTO {

    private String applyId;
    private String jobId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String jobStatus;
    private String candidateUserId;
    private String candidateFullName;
    private String candidateEmail;
    private String candidatePhone;
    private String candidateHeadline;
    private String currentStage;
    private Long appliedDate;
    private Long updatedAt;
    private String resumeUrl;
    private String coverMessage;
    private String recruiterNotes;
}
