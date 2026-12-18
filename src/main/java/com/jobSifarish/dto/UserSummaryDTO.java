package com.jobSifarish.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.security.role.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Summary representation of a platform user or admin account for administrative listings")
public class UserSummaryDTO {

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

    @Schema(description = "Profile image avatar URL", example = "https://s3.amazonaws.com/jobsifarish/profiles/user-101.jpg")
    private String profileImageUrl;

    @Schema(description = "Professional headline or job profile title", example = "Staff Software Engineer @ FinTech")
    private String headline;

    @Schema(description = "City", example = "Bangalore")
    private String city;

    @Schema(description = "State", example = "Karnataka")
    private String state;

    @Schema(description = "Country", example = "India")
    private String country;

    @Schema(description = "Whether user account is blocked / suspended", example = "false")
    private Boolean isBlocked;

    @Schema(description = "Whether user account has been soft-deleted / deactivated", example = "false")
    private Boolean isDeleted;

    @Schema(description = "Deletion timestamp in epoch milliseconds if deleted", example = "1730000000000")
    private Long deletedAt;

    @Schema(description = "Whether user is verified by admin as a mentor for live sessions", example = "true")
    private Boolean isMentorVerified;

    @Schema(description = "Whether user is actively accepting live consultation sessions", example = "true")
    private Boolean isAvailableForSession;

    @Schema(description = "Total number of abuse or violation reports filed against this user", example = "0")
    private Integer reportCount;

    @Schema(description = "Overall aggregate rating score (0.0 to 5.0)", example = "4.8")
    private Double overallRating;

    @Schema(description = "Booking cooldown expiry timestamp in epoch milliseconds if active", example = "1730000000000")
    private Long bookingCooldownUntil;

    @Schema(description = "Outstanding mentor penalty / gateway dues in INR", example = "0.0")
    private Double pendingDuesAmount;

    @Schema(description = "Account registration timestamp in epoch milliseconds", example = "1730000000000")
    private Long createdAt;

    @Schema(description = "Last successful login timestamp in epoch milliseconds", example = "1730000000000")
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
