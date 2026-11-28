package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.EducationDetailDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EducationDTO {
    private String educationId;
    private String educationType;
    private String schoolName;
    private String scoredMarks;
    private String totalMarks;
    private String boardName;
    private String location;
    private String educationTypeStream;
    private Long sessionStart;
    private Long sessionEnd;

    public static EducationDTO fromEntity(EducationDetailDO entity) {
        if (entity == null) return null;
        return EducationDTO.builder()
                .educationId(HashIdUtil.encode(entity.getEducationId()))
                .educationType(entity.getEducationType())
                .schoolName(entity.getSchoolName())
                .scoredMarks(entity.getScoredMarks())
                .totalMarks(entity.getTotalMarks())
                .boardName(entity.getBoardName())
                .location(entity.getLocation())
                .educationTypeStream(entity.getEducationTypeStream())
                .sessionStart(entity.getSessionStart())
                .sessionEnd(entity.getSessionEnd())
                .build();
    }
}
