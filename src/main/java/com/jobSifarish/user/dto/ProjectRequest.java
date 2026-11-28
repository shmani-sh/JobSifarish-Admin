package com.jobSifarish.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectRequest {

    private String experienceId;
    private String projectId;

    @NotBlank(message = "Project name is required")
    @Size(max = 150, message = "Project name cannot exceed 150 characters")
    private String projectName;

    private Long fromDate;
    private Long toDate;

    @Size(max = 3000, message = "Description cannot exceed 3000 characters")
    private String description;

    @Size(max = 255, message = "Technologies used cannot exceed 255 characters")
    private String techUsed;

    @Size(max = 500, message = "Project production URL cannot exceed 500 characters")
    private String projectProdUrl;

    @Size(max = 100, message = "Role played cannot exceed 100 characters")
    private String rolePlayed;
}
