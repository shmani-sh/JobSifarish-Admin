package com.jobSifarish.admin.dto;

import com.jobSifarish.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for admin modifying user profile details or administrative roles")
public class AdminUserProfileUpdateRequestDTO {

    @Schema(description = "Full name", example = "Aarav Sharma")
    private String fullName;

    @Schema(description = "Phone number", example = "+91 9876543210")
    private String phoneNumber;

    @Schema(description = "Professional headline or job title", example = "Lead Software Architect")
    private String headline;

    @Schema(description = "About Me summary")
    private String aboutMe;

    @Schema(description = "City", example = "Bangalore")
    private String city;

    @Schema(description = "State", example = "Karnataka")
    private String state;

    @Schema(description = "Country", example = "India")
    private String country;

    @Schema(description = "Address line")
    private String address;

    @Schema(description = "LinkedIn profile URL", example = "https://www.linkedin.com/in/aarav-sharma")
    private String linkedinUrl;

    @Schema(description = "GitHub profile URL", example = "https://github.com/aaravsharma")
    private String githubUrl;

    @Schema(description = "Portfolio / Personal website URL", example = "https://aaravsharma.dev")
    private String portfolioUrl;

    @Schema(description = "Twitter / X profile URL", example = "https://x.com/aaravsharma")
    private String twitterUrl;

    @Schema(description = "Platform role (USER, ADMIN, RECRUITER, MODERATOR)", example = "MENTOR")
    private Role role;

    @Schema(description = "Whether user is verified by admin as a mentor", example = "true")
    private Boolean isMentorVerified;

    @Schema(description = "Whether user account is blocked", example = "false")
    private Boolean isBlocked;
}
