package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobSifarish.enums.ConnectionStatus;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;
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
public class ConnectionItemDTO {

    private String connectionId;
    private String userId;
    private String conversationId;
    private String fullName;
    private String emailAddress;
    private String jobProfileName;
    private String city;
    private String state;
    private String country;
    private String profileImageUrl;
    private String connectionNote;
    private ConnectionStatus status;
    private String relationship;
    private Long createdAt;
    private Long connectedAt;

    // Rating & Network
    private double overAllRating;
    private Double rating;
    private int mutualConnectionsCount;

    // Live Consultation / Mentor Fields
    private boolean availableForSession;
    private boolean mentorVerified;
    private Double sessionRatePerMinute;
    private Double sessionDiscountPercentage;
    private Integer totalCompletedSessions;

    // Professional & Education Summary
    private String currentCompany;
    private String designation;
    private String educationInstitute;
    @Builder.Default
    private List<String> skills = Collections.emptyList();

    // Recommendation Context (Suggestions)
    private String suggestionReason;
    @Builder.Default
    private List<String> suggestionBadges = Collections.emptyList();

    public static ConnectionItemDTO fromEntity(UserFriendListDO friendDO, UserDO otherUser) {
        if (friendDO == null || otherUser == null) return null;

        String rel = friendDO.isAccepted() ? "CONNECTED" : "REQUEST_PENDING";

        String convId = null;
        if (friendDO.getUserDO() != null && friendDO.getRequestedUser() != null) {
            long p1 = Math.min(friendDO.getUserDO().getUserId(), friendDO.getRequestedUser().getUserId());
            long p2 = Math.max(friendDO.getUserDO().getUserId(), friendDO.getRequestedUser().getUserId());
            convId = "conv_" + p1 + "_" + p2;
        }

        return fromEntity(friendDO, otherUser, rel, convId);
    }

    public static ConnectionItemDTO fromEntity(
            UserFriendListDO friendDO,
            UserDO otherUser,
            String rel,
            String convId) {
        if (friendDO == null || otherUser == null) {
            return null;
        }

        String profileImg = otherUser.getProfileImageUrl();
        try {
            if (profileImg != null && !profileImg.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileImg);
                if (signed != null) {
                    profileImg = signed;
                }
            }
        } catch (Exception ignored) {
        }

        return ConnectionItemDTO.builder()
                .connectionId(HashIdUtil.encode(HashIdUtil.IdType.CONNECTION, friendDO.getFriendListId()))
                .userId(HashIdUtil.encodeUser(otherUser.getUserId()))
                .conversationId(convId)
                .fullName(otherUser.getFullName())
                .emailAddress(otherUser.getEmailAddress())
                .jobProfileName(otherUser.getJobProfileName())
                .city(otherUser.getCity())
                .state(otherUser.getState())
                .country(otherUser.getCountry())
                .profileImageUrl(profileImg)
                .connectionNote(friendDO.getConnectionNote())
                .status(friendDO.getStatus())
                .relationship(rel)
                .createdAt(friendDO.getCreatedAt())
                .connectedAt(friendDO.getConnectedAt())
                .overAllRating(otherUser.getOverAllRating())
                .rating(otherUser.getOverAllRating())
                .availableForSession(otherUser.isAvailableForSession())
                .mentorVerified(otherUser.isMentorVerified())
                .sessionRatePerMinute(otherUser.getSessionRatePerMinute())
                .sessionDiscountPercentage(otherUser.getSessionDiscountPercentage())
                .mutualConnectionsCount(0)
                .build();
    }

    @JsonProperty("isOpenForLiveSession")
    public boolean isOpenForLiveSession() {
        return availableForSession;
    }

    public void setOpenForLiveSession(boolean openForLiveSession) {
        this.availableForSession = openForLiveSession;
    }

    @JsonProperty("isVerifiedForLiveSession")
    public boolean isVerifiedForLiveSession() {
        return mentorVerified;
    }

    public void setVerifiedForLiveSession(boolean verifiedForLiveSession) {
        this.mentorVerified = verifiedForLiveSession;
    }
}
