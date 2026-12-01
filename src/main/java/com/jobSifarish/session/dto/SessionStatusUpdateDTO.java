package com.jobSifarish.session.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Admin status change for a live session")
public class SessionStatusUpdateDTO {

    @NotBlank(message = "Status is required (CANCELLED or COMPLETED)")
    @Pattern(regexp = "(?i)CANCELLED|CANCEL|COMPLETED|COMPLETE",
            message = "Admins can only set a session to CANCELLED (refunds a paid session) or COMPLETED (starts the payout hold)")
    @Schema(description = "Target session status", example = "CANCELLED")
    private String status;

    @NotBlank(message = "Remarks are required for every admin status change")
    @Size(max = 500, message = "Remarks cannot exceed 500 characters")
    @Schema(description = "Reason, shown to the participants and kept in the audit log", example = "Mentor did not join; verified with learner")
    private String remarks;
}
