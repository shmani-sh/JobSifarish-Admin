package com.jobSifarish.user.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    @Size(max = 100, message = "Full name cannot exceed 100 characters")
    private String fullName;

    @Size(max = 20, message = "Mobile number cannot exceed 20 characters")
    private String mobileNumber;

    @Size(max = 100, message = "Job profile name cannot exceed 100 characters")
    private String jobProfileName;

    @Size(max = 100, message = "City name cannot exceed 100 characters")
    private String city;

    @Size(max = 100, message = "State name cannot exceed 100 characters")
    private String state;

    @Size(max = 100, message = "Country name cannot exceed 100 characters")
    private String country;

    @Size(max = 255, message = "Address cannot exceed 255 characters")
    private String address;

    @Size(max = 20, message = "Gender cannot exceed 20 characters")
    private String gender;

    private Long dob;

    @Size(max = 3000, message = "About me cannot exceed 3000 characters")
    private String aboutMe;

    @Size(max = 1000, message = "Language cannot exceed 1000 characters")
    private String language;

    private Boolean availableForSession;

    @Size(max = 500, message = "LinkedIn URL cannot exceed 500 characters")
    private String linkedinUrl;

    @Size(max = 500, message = "GitHub URL cannot exceed 500 characters")
    private String githubUrl;

    @Size(max = 500, message = "Portfolio URL cannot exceed 500 characters")
    private String portfolioUrl;

    @Size(max = 500, message = "Twitter URL cannot exceed 500 characters")
    private String twitterUrl;
}
