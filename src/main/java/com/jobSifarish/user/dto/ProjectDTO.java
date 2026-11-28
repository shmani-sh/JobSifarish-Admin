package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.ProjectDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDTO {
    private String projectId;
    private String experienceId;
    private String projectName;
    private Long fromDate;
    private Long toDate;
    private String description;
    private String techUsed;
    private String projectProdUrl;
    private String rolePlayed;

    public static ProjectDTO fromEntity(ProjectDO entity) {
        if (entity == null) return null;
        String expId = (entity.getProfessionalDO() != null && entity.getProfessionalDO().getProfessionalId() != null)
                ? HashIdUtil.encode(entity.getProfessionalDO().getProfessionalId()) : null;
        return ProjectDTO.builder()
                .projectId(HashIdUtil.encode(entity.getProjectId()))
                .experienceId(expId)
                .projectName(entity.getProjectName())
                .fromDate(entity.getFromDate())
                .toDate(entity.getToDate())
                .description(entity.getDiscription())
                .techUsed(entity.getTechUsed())
                .projectProdUrl(entity.getProjectProdUrl())
                .rolePlayed(entity.getRolePlayed())
                .build();
    }
}
