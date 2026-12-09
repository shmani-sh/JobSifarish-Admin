package com.jobSifarish.dto;

import com.jobSifarish.security.role.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

/** Creation of an internal employee account in {@code public.admin_user_model} by an authenticated administrator. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "password")
@Schema(description = "Internal staff account provisioning (ADMIN only)")
public class SignupRequestDTO {

    @NotBlank(message = "Full name is required")
    @Size(max = 150, message = "Full name cannot exceed 150 characters")
    private String fullName;

    @NotBlank(message = "Email address is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 12, max = 128, message = "Password must be 12-128 characters")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$",
            message = "Password must contain upper-case, lower-case, a digit and a special character")
    private String password;

    @Size(max = 20, message = "Phone number cannot exceed 20 characters")
    private String phoneNumber;

    @NotNull(message = "Role is required: ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE")
    @Schema(description = "ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE", example = "OPERATIONS")
    private Role role;

    @Size(max = 50)
    private String employeeCode;

    @Size(max = 100)
    private String department;

    @Size(max = 150)
    private String designation;

    @Size(max = 50)
    private String employmentType;

    @Size(max = 150)
    private String workLocation;

    public void setEmail(String email) {
        this.email = email == null ? null : email.trim();
    }
}
