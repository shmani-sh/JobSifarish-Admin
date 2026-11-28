package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillDTO {
    private String skillId;
    private String skillName;

    public static SkillDTO fromEntity(SkillSetDO skillDO) {
        if (skillDO == null) return null;
        return SkillDTO.builder()
                .skillId(HashIdUtil.encode(skillDO.getSkillRefrenceId() != null ? skillDO.getSkillRefrenceId() : skillDO.getSkillId()))
                .skillName(skillDO.getSkill())
                .build();
    }
}
