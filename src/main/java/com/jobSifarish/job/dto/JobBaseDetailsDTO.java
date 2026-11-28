package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.enums.JobStatus;
import lombok.*;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobBaseDetailsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long rawJobId;
    private String jobId; // 36-char masked
    private String jobTitle;
    private String companyName;
    private String description;
    private String roleAndResponsibility;
    private String location;
    private String workplaceType;
    private String joiningType;
    private String offerPackage;
    private String currency;
    private Double expRequired;
    private Double maxExp;
    private String jobStreams;
    private String internalJobId;
    private Long deadline;
    private JobStatus status;
    private String remarks;
    private Long postDate;
    private Long createdAt;
    private Long updatedAt;

    private Long posterUserId; // Unmasked recruiter ID for ownership checks
    private RecruiterSummaryDTO postedBy;
    private List<String> skills;
    private List<String> jobTypes;
}
