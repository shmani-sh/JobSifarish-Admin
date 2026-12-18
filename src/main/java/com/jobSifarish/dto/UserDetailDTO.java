package com.jobSifarish.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dto.*;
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
@Schema(description = "Comprehensive 360-degree user or internal admin profile details")
public class UserDetailDTO {

    @Schema(description = "Encrypted 36-char user UUID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String userId;

    @Schema(description = "Internal database numeric ID", example = "101")
    private Long numericId;

    @Schema(description = "Full name", example = "Aarav Sharma")
    private String fullName;

    @Schema(description = "Email address", example = "aarav.sharma@example.com")
    private String email;

    @Schema(description = "Phone number", example = "+91 9876543210")
    private String phoneNumber;

    @Schema(description = "Assigned user role (USER, RECRUITER, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE, ADMIN)", example = "USER")
    private Role role;

    @Schema(description = "Employee code (internal admin accounts only)")
    private String employeeCode;

    @Schema(description = "Department (internal admin accounts only)")
    private String department;

    @Schema(description = "Designation (internal admin accounts only)")
    private String designation;

    @Schema(description = "Employment type (internal admin accounts only)")
    private String employmentType;

    @Schema(description = "Employment status (internal admin accounts only)")
    private String employmentStatus;

    @Schema(description = "Work location (internal admin accounts only)")
    private String workLocation;

    @Schema(description = "Joining date in epoch milliseconds (internal admin accounts only)")
    private Long joiningDate;

    @Schema(description = "Profile image avatar URL")
    private String profileImageUrl;

    @Schema(description = "Cover banner image URL")
    private String coverImageUrl;

    @Schema(description = "Professional headline or job profile title", example = "Staff Software Engineer @ FinTech")
    private String headline;

    @Schema(description = "Bio / About Me statement")
    private String aboutMe;

    @Schema(description = "Gender", example = "Male")
    private String gender;

    @Schema(description = "Date of birth (epoch ms)")
    private Long dob;

    @Schema(description = "Address line")
    private String address;

    @Schema(description = "City", example = "Bangalore")
    private String city;

    @Schema(description = "State", example = "Karnataka")
    private String state;

    @Schema(description = "Country", example = "India")
    private String country;

    @Schema(description = "Language preference", example = "English")
    private String language;

    @Schema(description = "LinkedIn profile URL", example = "https://www.linkedin.com/in/aarav-sharma")
    private String linkedinUrl;

    @Schema(description = "GitHub profile URL", example = "https://github.com/aaravsharma")
    private String githubUrl;

    @Schema(description = "Portfolio / Personal website URL", example = "https://aaravsharma.dev")
    private String portfolioUrl;

    @Schema(description = "Twitter / X profile URL", example = "https://x.com/aaravsharma")
    private String twitterUrl;

    @Schema(description = "Whether email address is verified", example = "true")
    private Boolean isEmailVerified;

    @Schema(description = "Whether account is blocked / suspended", example = "false")
    private Boolean isBlocked;

    @Schema(description = "Whether account has been soft-deleted / deactivated", example = "false")
    private Boolean isDeleted;

    @Schema(description = "Deletion timestamp in epoch milliseconds if deleted", example = "1730000000000")
    private Long deletedAt;

    @Schema(description = "Whether user is verified by admin as a mentor for live sessions", example = "true")
    private Boolean isMentorVerified;

    @Schema(description = "Whether user is actively accepting live consultation sessions", example = "true")
    private Boolean isAvailableForSession;

    @Schema(description = "Session consultation rate per minute in INR", example = "25.0")
    private Double sessionRatePerMinute;

    @Schema(description = "Promotional discount percentage on consultation sessions", example = "10.0")
    private Double sessionDiscountPercentage;

    @Schema(description = "Calculated profile completeness percentage (0 to 100)", example = "92")
    private Integer profileCompleteness;

    @Schema(description = "Overall aggregate rating score (0.0 to 5.0)", example = "4.8")
    private Double overallRating;

    @Schema(description = "Total ratings / reviews count received", example = "12")
    private Integer ratingsCount;

    @Schema(description = "Total violation / abuse reports filed against this user", example = "0")
    private Integer reportCount;

    @Schema(description = "Total accepted connections / friends count", example = "45")
    private Integer totalConnections;

    @Schema(description = "Total consultation sessions hosted as a mentor", example = "15")
    private Integer hostedSessionsCount;

    @Schema(description = "Total consultation sessions booked as a learner", example = "3")
    private Integer bookedSessionsCount;

    @Schema(description = "Total jobs posted on platform as recruiter", example = "2")
    private Integer jobsPostedCount;

    @Schema(description = "Total job applications submitted as candidate", example = "7")
    private Integer jobsAppliedCount;

    @Schema(description = "User skills with endorsement information")
    @Builder.Default
    private List<SkillDTO> skills = Collections.emptyList();

    @Schema(description = "Education history")
    @Builder.Default
    private List<EducationDTO> educations = Collections.emptyList();

    @Schema(description = "Work experience history")
    @Builder.Default
    private List<ExperienceDTO> experiences = Collections.emptyList();

    @Schema(description = "User honors, awards, and achievements")
    @Builder.Default
    private List<AchievementDTO> achievements = Collections.emptyList();

    @Schema(description = "Reviews and ratings received by this user")
    @Builder.Default
    private List<RatingReviewDTO> ratings = Collections.emptyList();

    @Schema(description = "Abuse or violation reports filed against this user (forensic details)")
    @Builder.Default
    private List<ReportDetailsDTO> reports = Collections.emptyList();

    @Schema(description = "Booking cooldown expiry timestamp in epoch milliseconds if active")
    private Long bookingCooldownUntil;

    @Schema(description = "Whether user currently has an active booking cooldown")
    private Boolean cooldownActive;

    @Schema(description = "Outstanding mentor penalty / gateway dues in INR")
    private Double pendingDuesAmount;

    @Schema(description = "Account registration timestamp in epoch milliseconds")
    private Long createdAt;

    @Schema(description = "Last successful login timestamp in epoch milliseconds")
    private Long lastLoginAt;

    @Schema(description = "Last time the user used the site (epoch ms); the last login when no activity was recorded yet")
    private Long lastActiveAt;

    @Schema(description = "Whole days since lastActiveAt", example = "3")
    private Long daysSinceActive;

    @Schema(description = "Whole days since the account was created", example = "412")
    private Long memberForDays;

    @Schema(description = "How long the user has been a member", example = "1 year 1 month")
    private String memberFor;
}
