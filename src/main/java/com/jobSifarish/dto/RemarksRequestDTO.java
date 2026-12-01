package com.jobSifarish.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/** Body for admin actions that only need a justification (kept in the audit log). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemarksRequestDTO {

    @NotBlank(message = "Remarks are required for this action")
    @Size(max = 2000, message = "Remarks cannot exceed 2000 characters")
    @Schema(example = "Verified impersonation complaint")
    private String remarks;
}
