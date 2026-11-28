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
public class JobApplicationResponseDTO {

    private String applicationId; // 36-char masked
    private String jobId; // 36-char masked
    private String jobTitle;
    private String companyName;
    private String location;

    // Candidate Basic Details
    private String candidateId; // 36-char masked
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

    // Resume Details (Purely Downloadable & Uploadable URLs - No internal raw paths)
    private Boolean hasResume;
    private String downloadUrl; // Pre-signed GET URL for downloading the resume
    private String resumeUrl; // Pre-signed download link or external URL
    private String uploadUrl; // S3 pre-signed upload URL for direct PUT upload by frontend

    // Application Metadata
    private String message;
    private ApplicationStage stage;
    private Long appliedDate;
    private Long updatedAt;
    private String recruiterNotes;
}
