package com.jobSifarish.job.dto;

import com.jobSifarish.enums.ApplicationStage;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicantStageUpdateRequestDTO {

    @NotNull(message = "Application stage is required")
    private ApplicationStage stage;

    private String recruiterNotes;
}
