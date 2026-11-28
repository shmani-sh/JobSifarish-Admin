package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.enums.JobStatus;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobResponseDTO {

    private String jobId; // 36-char masked
    private String jobTitle;
    private String companyName;
    private String description;
    private String roleAndResponsibility;
    private String location;
    private String workplaceType; // "REMOTE", "HYBRID", "ON_SITE"
    private String joiningType;
    private String offerPackage;
    private String currency;
    private Double expRequired; // Minimum experience
    private Double maxExp; // Maximum experience
    private String jobStreams;
    private String internalJobId;
    private Long deadline;
    private Long viewsCount; // Visible to post owner and Admin only
    private JobStatus status;
    private String remarks;
    private Long postDate;
    private Long createdAt;
    private Long updatedAt;

    private List<String> skills;
    private List<String> jobTypes;

    private RecruiterSummaryDTO postedBy;
    private Integer applicantCount;

    // Authenticated user contextual badges
    private Boolean isBookmarked;
    private Boolean hasApplied;
    private String myApplicationId; // 36-char masked if applied
    private String myApplicationStage;

    // Smart Profile & Search Matching Badges
    private Integer matchScore; // 0 to 100%
    private List<String> matchedSkills;
    private List<String> missingSkills;
}
