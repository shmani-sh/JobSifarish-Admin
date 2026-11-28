package com.jobSifarish.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for updating a user's account block/active status")
public class AdminUserStatusUpdateRequestDTO {

    @Schema(description = "Target account status (true = blocked, false = unblocked/active)", example = "true")
    private Boolean isBlocked;

    @Schema(description = "Target account deletion status (true = soft-deleted, false = restored/active)", example = "false")
    private Boolean isDeleted;

    @Schema(description = "Optional administrative reason or remarks for audit logs", example = "Multiple spam complaints verified by moderation team")
    private String remarks;
}
