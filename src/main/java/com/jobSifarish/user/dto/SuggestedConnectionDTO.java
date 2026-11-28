package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuggestedConnectionDTO {

    private String userId;
    private String fullName;
    private String jobProfileName;
    private String city;
    private String state;
    private String country;
    private String profileImageUrl;

    // Rating & Live Session / Mentor Badges
    private double overAllRating;
    private Double rating;
    private boolean availableForSession;
    private boolean isVerifiedForLiveSession;
    private Double sessionRatePerMinute;
    private Double sessionDiscountPercentage;
    private Integer totalCompletedSessions;

    // Network Context (Approach B)
    private int mutualConnectionsCount;
    private String suggestionReason;
    @Builder.Default
    private List<String> suggestionBadges = Collections.emptyList();

    public static SuggestedConnectionDTO fromEntity(
            UserDO user,
            int mutualConnectionsCount,
            String suggestionReason,
            List<String> suggestionBadges) {
        if (user == null) return null;

        String profileImg = user.getProfileImageUrl();
        try {
            if (profileImg != null && !profileImg.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileImg);
                if (signed != null) {
                    profileImg = signed;
                }
            }
        } catch (Exception ignored) {
        }

        return SuggestedConnectionDTO.builder()
                .userId(HashIdUtil.encodeUser(user.getUserId()))
                .fullName(user.getFullName())
                .jobProfileName(user.getJobProfileName())
                .city(user.getCity())
                .state(user.getState())
                .country(user.getCountry())
                .profileImageUrl(profileImg)
                .overAllRating(user.getOverAllRating())
                .rating(user.getOverAllRating())
                .availableForSession(user.isAvailableForSession())
                .isVerifiedForLiveSession(user.isMentorVerified())
                .sessionRatePerMinute(user.getSessionRatePerMinute())
                .sessionDiscountPercentage(user.getSessionDiscountPercentage())
                .mutualConnectionsCount(mutualConnectionsCount)
                .suggestionReason(suggestionReason)
                .suggestionBadges(suggestionBadges != null ? suggestionBadges : Collections.emptyList())
                .build();
    }

    // Backward-compatibility alias
    @JsonProperty("isOpenForLiveSession")
    public boolean isOpenForLiveSession() {
        return availableForSession;
    }

    public void setOpenForLiveSession(boolean openForLiveSession) {
        this.availableForSession = openForLiveSession;
    }
}
