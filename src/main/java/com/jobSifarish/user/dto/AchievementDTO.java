package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.AchievementDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AchievementDTO {
    private String achievementId;
    private String achievement;

    public static AchievementDTO fromEntity(AchievementDO entity) {
        if (entity == null) return null;
        return AchievementDTO.builder()
                .achievementId(HashIdUtil.encode(entity.getAchievementId()))
                .achievement(entity.getAchievement())
                .build();
    }
}
