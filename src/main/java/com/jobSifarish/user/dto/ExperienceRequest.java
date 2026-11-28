package com.jobSifarish.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceRequest {

    @NotBlank(message = "Company name is required")
    @Size(max = 150, message = "Company name cannot exceed 150 characters")
    private String companyName;

    @NotBlank(message = "Designation is required")
    @Size(max = 100, message = "Designation cannot exceed 100 characters")
    private String designation;

    private Long joinedFrom;
    private Long toDate;

    @Size(max = 50, message = "Joining type cannot exceed 50 characters")
    private String joiningType;

    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    @Size(max = 3000, message = "Description cannot exceed 3000 characters")
    private String description;
}
