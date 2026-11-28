package com.jobSifarish.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request payload for applying for mentor verification")
public class MentorVerificationRequestDTO {

    @Schema(description = "Optional note or pitch explaining domain expertise and mentorship focus", example = "10+ years experience in distributed systems and cloud architecture.")
    private String remarks;
}
