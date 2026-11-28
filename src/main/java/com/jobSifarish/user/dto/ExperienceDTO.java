package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceDTO {
    private String experienceId;
    private String companyName;
    private String designation;
    private Long joinedFrom;
    private Long toDate;
    private String joiningType;
    private String location;
    private String description;
    @Builder.Default
    private List<ProjectDTO> projects = Collections.emptyList();

    public static ExperienceDTO fromEntity(ProfessionalDO entity) {
        if (entity == null) return null;

        List<ProjectDTO> projectList = Collections.emptyList();
        if (entity.getProjectDOs() != null && !entity.getProjectDOs().isEmpty()) {
            projectList = entity.getProjectDOs().stream()
                    .map(ProjectDTO::fromEntity)
                    .toList();
        }

        return ExperienceDTO.builder()
                .experienceId(HashIdUtil.encode(entity.getProfessionalId()))
                .companyName(entity.getCompanyName())
                .designation(entity.getDesignation())
                .joinedFrom(entity.getJoinedFrom())
                .toDate(entity.getToDate())
                .joiningType(entity.getJoiningType())
                .location(entity.getLocation())
                .description(entity.getDescription())
                .projects(projectList)
                .build();
    }
}
