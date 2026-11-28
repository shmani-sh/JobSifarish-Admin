package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.enums.ApplicationStage;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobApplicantResponseDTO {

    private String applicationId; // masked application ID

    // Candidate Basic Details
    private String candidateId; // masked candidate user ID
    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;
    private String candidateProfileImage;
    private String candidateHeadline;
    private String candidateAboutMe;
    private String candidateCity;
    private String candidateState;
    private String candidateCountry;
    private String candidateGender;

    // Skills
    private List<String> skills;
    private List<String> candidateSkills;

    // Resume Details (Purely Downloadable URL - No internal raw paths)
    private Boolean hasResume;
    private String downloadUrl; // Pre-signed GET URL for downloading the resume
    private String resumeUrl; // Pre-signed download link or URL

    // Application Metadata
    private String message;
    private ApplicationStage stage;
    private Long appliedDate;
    private Long updatedAt;
    private String recruiterNotes;
}
