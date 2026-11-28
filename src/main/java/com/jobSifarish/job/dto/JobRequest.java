package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.jobSifarish.enums.JobStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRequest {

    @NotBlank(message = "Job title is required")
    private String jobTitle;

    @NotBlank(message = "Company name is required")
    private String companyName;

    @NotBlank(message = "Description is required")
    private String description;

    @JsonAlias({"roleAndResposibility", "role"})
    private String roleAndResponsibility;

    @NotBlank(message = "Location is required")
    private String location;

    private String workplaceType; // "REMOTE", "HYBRID", "ON_SITE"

    private String joiningType; // e.g. "Full-time", "Contract", "Internship"

    private String offerPackage; // e.g. "20 - 30 LPA"

    private String currency; // default "INR", "USD", etc.

    @PositiveOrZero(message = "Experience required must be zero or positive")
    private Double expRequired; // Minimum years

    @PositiveOrZero(message = "Maximum experience must be zero or positive")
    private Double maxExp; // Maximum years cap

    private String jobStreams; // e.g. "Software Engineering", "Product"

    private String internalJobId; // Requisition ID in internal HR system

    private Long deadline; // Application closing timestamp (epoch ms)

    private JobStatus status;

    private List<String> skills;

    private List<String> jobTypes;
}
