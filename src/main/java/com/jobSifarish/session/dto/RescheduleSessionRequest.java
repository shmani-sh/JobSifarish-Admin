package com.jobSifarish.session.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request to propose a new schedule time for an accepted or confirmed session")
public class RescheduleSessionRequest {

    @NotNull(message = "New scheduled start time is required")
    @Schema(description = "Proposed new epoch start timestamp in milliseconds", example = "1792300000000")
    private Long newScheduledStartTime;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    @Schema(description = "Optional reason or note for requesting the reschedule", example = "Unexpected schedule conflict at work")
    private String reason;
}
