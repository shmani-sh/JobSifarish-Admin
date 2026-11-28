package com.jobSifarish.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "Old password cannot be blank")
    private String oldPassword;

    @NotNull(message = "OTP is required")
    @Positive(message = "OTP must be a valid positive number")
    private Integer otp;

    @NotBlank(message = "Password is required")
    @Size(min = 10, max = 64, message = "Password must be at least 10 characters long")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#^+=_\\-~(){}\\[\\]<>,.:;\\\\/|]).{10,}$",
        message = "Password must be at least 10 characters and contain at least one uppercase letter, one lowercase letter, one number, and one special character"
    )
    private String newPassword;
}
