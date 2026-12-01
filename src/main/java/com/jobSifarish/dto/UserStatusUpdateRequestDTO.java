package com.jobSifarish.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Block / unblock (and, for ADMIN, soft delete / restore) an account")
public class UserStatusUpdateRequestDTO {

    @Schema(description = "true = block (logs the user out, cancels & refunds upcoming sessions), false = unblock", example = "true")
    private Boolean isBlocked;

    @Schema(description = "ADMIN only. true = soft delete, false = restore", example = "false")
    private Boolean isDeleted;

    @NotBlank(message = "Remarks are required for account status changes (kept in the audit log)")
    @Size(max = 2000, message = "Remarks cannot exceed 2000 characters")
    @Schema(example = "Multiple spam complaints verified by moderation team")
    private String remarks;
}
