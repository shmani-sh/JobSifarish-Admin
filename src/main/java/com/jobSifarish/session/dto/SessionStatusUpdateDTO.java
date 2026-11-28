package com.jobSifarish.session.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Admin status update request for a live consultation meeting")
public class SessionStatusUpdateDTO {

    @NotBlank(message = "Status is required (CONFIRMED, COMPLETED, CANCELLED, DISPUTED)")
    @Schema(description = "Target session status", example = "CANCELLED")
    private String status;

    @Schema(description = "Administrative reason or audit remarks", example = "Cancelled due to verified mentor technical issues")
    private String remarks;
}