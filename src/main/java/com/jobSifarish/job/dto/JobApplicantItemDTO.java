package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Applicant summary item for job application moderation")
public class JobApplicantItemDTO {

    private String applyId;
    private String candidateUserId;
    private String candidateFullName;
    private String candidateEmail;
    private String candidatePhone;
    private String candidateHeadline;
    private String currentStage; // APPLIED, SHORTLISTED, INTERVIEWING, OFFERED, REJECTED
    private Long appliedDate;
    private String resumeUrl;
    private String recruiterNotes;
}