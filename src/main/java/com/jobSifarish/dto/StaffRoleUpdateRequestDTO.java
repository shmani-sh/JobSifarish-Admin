package com.jobSifarish.dto;

import com.jobSifarish.admin.enums.AdminRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for changing an internal staff member's role (ADMIN only)")
public class StaffRoleUpdateRequestDTO {

    @NotNull(message = "Staff role is required: ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE")
    @Schema(description = "Target staff role: ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE", example = "OPERATIONS")
    private AdminRole role;

    @NotBlank(message = "Remarks are required for staff role changes (kept in the audit log)")
    @Size(max = 2000, message = "Remarks cannot exceed 2000 characters")
    @Schema(example = "Moved to finance operations team")
    private String remarks;
}
