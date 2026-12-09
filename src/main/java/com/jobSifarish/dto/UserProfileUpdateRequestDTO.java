package com.jobSifarish.dto;

import com.jobSifarish.security.role.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for updating profile details (or customer platform role USER/RECRUITER)")
public class UserProfileUpdateRequestDTO {

    @Size(max = 150, message = "Full name cannot exceed 150 characters")
    @Pattern(regexp = ".*\\S.*", message = "Full name cannot be blank")
    @Schema(description = "Full name", example = "Aarav Sharma")
    private String fullName;

    @Size(max = 20, message = "Phone number cannot exceed 20 characters")
    @Schema(description = "Phone number", example = "+91 9876543210")
    private String phoneNumber;

    @Size(max = 150, message = "Headline cannot exceed 150 characters")
    @Schema(description = "Professional headline or job title", example = "Lead Software Architect")
    private String headline;

    @Size(max = 3000, message = "About Me summary cannot exceed 3000 characters")
    @Schema(description = "About Me summary")
    private String aboutMe;

    @Size(max = 150, message = "City cannot exceed 150 characters")
    @Schema(description = "City", example = "Bangalore")
    private String city;

    @Size(max = 150, message = "State cannot exceed 150 characters")
    @Schema(description = "State", example = "Karnataka")
    private String state;

    @Size(max = 150, message = "Country cannot exceed 150 characters")
    @Schema(description = "Country", example = "India")
    private String country;

    @Size(max = 255, message = "Address cannot exceed 255 characters")
    @Schema(description = "Address line")
    private String address;

    @Size(max = 500, message = "LinkedIn URL cannot exceed 500 characters")
    @Schema(description = "LinkedIn profile URL", example = "https://www.linkedin.com/in/aarav-sharma")
    private String linkedinUrl;

    @Size(max = 500, message = "GitHub URL cannot exceed 500 characters")
    @Schema(description = "GitHub profile URL", example = "https://github.com/aaravsharma")
    private String githubUrl;

    @Size(max = 500, message = "Portfolio URL cannot exceed 500 characters")
    @Schema(description = "Portfolio / Personal website URL", example = "https://aaravsharma.dev")
    private String portfolioUrl;

    @Size(max = 500, message = "Twitter URL cannot exceed 500 characters")
    @Schema(description = "Twitter / X profile URL", example = "https://x.com/aaravsharma")
    private String twitterUrl;

    @Schema(description = "Platform customer role (USER or RECRUITER)", example = "USER")
    private Role role;

    @Schema(description = "Whether user is verified by admin as a mentor", example = "true")
    private Boolean isMentorVerified;

    @Schema(description = "Whether user account is blocked", example = "false")
    private Boolean isBlocked;
}
