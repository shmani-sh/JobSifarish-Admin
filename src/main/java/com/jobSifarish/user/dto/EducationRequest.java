package com.jobSifarish.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EducationRequest {

    @NotBlank(message = "Education type is required (e.g. Bachelor of Technology)")
    @Size(max = 100, message = "Education type cannot exceed 100 characters")
    private String educationType;

    @NotBlank(message = "School/College/University name is required")
    @Size(max = 150, message = "School name cannot exceed 150 characters")
    private String schoolName;

    @Size(max = 50, message = "Scored marks cannot exceed 50 characters")
    private String scoredMarks;

    @Size(max = 50, message = "Total marks cannot exceed 50 characters")
    private String totalMarks;

    @Size(max = 100, message = "Board name cannot exceed 100 characters")
    private String boardName;

    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    @Size(max = 100, message = "Stream cannot exceed 100 characters")
    private String educationTypeStream;

    private Long sessionStart;
    private Long sessionEnd;
}
