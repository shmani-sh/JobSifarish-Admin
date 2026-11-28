package com.jobSifarish.admin.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.user.dto.AchievementDTO;
import com.jobSifarish.user.dto.EducationDTO;
import com.jobSifarish.user.dto.ExperienceDTO;
import com.jobSifarish.user.dto.SkillDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Mentor verification request details for administrative review")
public class MentorVerificationItemDTO {

    @Schema(description = "Encrypted request ID", example = "523e1144-8846-52bb-b1da-58479ba54999")
    private String requestId;

    @Schema(description = "Encrypted 36-char user public UUID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String userId;

    @Schema(description = "Candidate full name", example = "Aarav Sharma")
    private String fullName;

    @Schema(description = "Email address", example = "aarav.sharma@example.com")
    private String email;

    @Schema(description = "Phone number", example = "+91 9876543210")
    private String phoneNumber;

    @Schema(description = "Profile avatar URL")
    private String profileImageUrl;

    @Schema(description = "Professional headline", example = "Staff AI Architect @ Global Tech")
    private String headline;

    @Schema(description = "City", example = "Bangalore")
    private String city;

    @Schema(description = "State", example = "Karnataka")
    private String state;

    @Schema(description = "Country", example = "India")
    private String country;

    @Schema(description = "About me / mentor bio")
    private String aboutMe;

    // Social Media Profiles for Identity & Background Verification
    @Schema(description = "LinkedIn profile URL for credential verification", example = "https://www.linkedin.com/in/aarav-sharma")
    private String linkedinUrl;

    @Schema(description = "GitHub profile URL for code/contribution verification", example = "https://github.com/aaravsharma")
    private String githubUrl;

    @Schema(description = "Personal website / portfolio URL", example = "https://aaravsharma.dev")
    private String portfolioUrl;

    @Schema(description = "Twitter / X profile URL", example = "https://x.com/aaravsharma")
    private String twitterUrl;

    // Consultation pricing
    @Schema(description = "Proposed consultation rate per minute in INR", example = "25.0")
    private Double sessionRatePerMinute;

    @Schema(description = "Promotional discount percentage", example = "10.0")
    private Double sessionDiscountPercentage;

    @Schema(description = "Custom platform commission percentage set for this mentor", example = "8.0")
    private Double customCommissionPercentage;

    // Verification Workflow Status
    @Schema(description = "Request status: PENDING, APPROVED, REJECTED", example = "PENDING")
    private String status;

    @Schema(description = "Timestamp when mentor application was submitted (epoch ms)")
    private Long requestedAt;

    @Schema(description = "Timestamp when reviewed by administrator (epoch ms)")
    private Long reviewedAt;

    @Schema(description = "Email of administrator who performed the review")
    private String reviewedByAdmin;

    @Schema(description = "Administrative audit remarks or rejection reasoning")
    private String remarks;

    @Schema(description = "Current mentor verification badge status", example = "false")
    private Boolean isMentorVerified;

    // Rich credential collections
    @Builder.Default
    private List<SkillDTO> skills = Collections.emptyList();

    @Builder.Default
    private List<ExperienceDTO> experiences = Collections.emptyList();

    @Builder.Default
    private List<EducationDTO> educations = Collections.emptyList();

    @Builder.Default
    private List<AchievementDTO> achievements = Collections.emptyList();
}
