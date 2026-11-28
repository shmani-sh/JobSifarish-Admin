package com.jobSifarish.user.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillsSyncRequest {

    @NotEmpty(message = "Skills list cannot be empty")
    private List<String> skills;
}
