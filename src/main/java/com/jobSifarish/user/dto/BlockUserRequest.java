package com.jobSifarish.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Optional payload when blocking a user")
public class BlockUserRequest {

    @Size(max = 255, message = "Reason cannot exceed 255 characters")
    @Schema(description = "Optional reason for blocking", example = "Unwanted solicitation or spam")
    private String reason;
}
