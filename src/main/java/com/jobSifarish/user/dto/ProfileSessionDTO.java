package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.UserDO;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileSessionDTO {

    private boolean availableForSession;
    private boolean mentorVerified;
    private Double sessionRatePerMinute;
    private Double sessionDiscountPercentage;
    private Integer totalCompletedSessions;
    private Double rating;

    public static ProfileSessionDTO fromEntity(UserDO user) {
        return fromEntity(user, null);
    }

    public static ProfileSessionDTO fromEntity(UserDO user, Integer totalCompletedSessions) {
        if (user == null) {
            return null;
        }
        return ProfileSessionDTO.builder()
                .availableForSession(user.isAvailableForSession())
                .mentorVerified(user.isMentorVerified())
                .sessionRatePerMinute(user.getSessionRatePerMinute())
                .sessionDiscountPercentage(user.getSessionDiscountPercentage())
                .totalCompletedSessions(totalCompletedSessions)
                .rating(user.getOverAllRating())
                .build();
    }
}
