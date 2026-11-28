package com.jobSifarish.admin.dto;

import com.jobSifarish.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for admin onboarding and registration")
public class AdminSignupRequestDTO {

    @NotBlank(message = "Full name is required")
    @Schema(description = "Full name of the administrator", example = "System Admin")
    private String fullName;

    @NotBlank(message = "Email address is required")
    @Email(message = "Invalid email format")
    @Schema(description = "Administrative email address", example = "admin@jobsifarish.com")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    @Schema(description = "Account password", example = "Password@123")
    private String password;

    @Schema(description = "Contact phone number", example = "+91 9876543210")
    private String phoneNumber;

    @Builder.Default
    @Schema(description = "Assigned user role", example = "ADMIN")
    private Role role = Role.ADMIN;

    @Schema(description = "Master secret key required for bootstrapping root administrator accounts", example = "JobSifarishAdmin@2026")
    private String adminSecretKey;
}
