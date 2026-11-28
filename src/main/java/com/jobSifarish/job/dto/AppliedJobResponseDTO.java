package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.enums.JobStatus;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AppliedJobResponseDTO {

    // Application details
    private String applicationId;
    private ApplicationStage stage;
    private Boolean active;
    private Long appliedDate;
    private Long updatedAt;
    private String message;
    private Boolean hasResume;
    private String downloadUrl;
    private String resumeUrl;
    private String recruiterNotes;

    @JsonProperty("isWithdrawn")
    public Boolean isWithdrawn() {
        return stage == ApplicationStage.WITHDRAWN || Boolean.FALSE.equals(active);
    }

    // Full Job Details
    private String jobId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String workplaceType;
    private String joiningType;
    private String offerPackage;
    private String currency;
    private Double expRequired;
    private Double maxExp;
    private String jobStreams;
    private String description;
    private String roleAndResponsibility;
    private JobStatus status;
    private Long postDate;
    private Long deadline;
    private Long viewsCount;
    private Long applicantsCount;
    private List<String> skills;
    private List<String> jobTypes;

    // Recruiter Info
    private String recruiterName;
    private String recruiterHeadline;
    private String recruiterAvatar;

    // Candidate Info (for admin platform view)
    private String candidateId;
    private String candidateName;
    private String candidateEmail;
}
