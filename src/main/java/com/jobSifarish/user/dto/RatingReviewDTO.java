package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.UserRatingDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RatingReviewDTO {
    private String ratingId;
    private double ratingValue;
    private String userRemark;
    private String reviewerUserId;
    private String reviewerName;
    private String reviewerDesignation; // Reviewer position / job profile name
    private String reviewerProfileImageUrl;
    private Long createdTime;
    private boolean isMyReview;
    private boolean verifiedSession;
    private String sessionId;

    public static RatingReviewDTO fromEntity(UserRatingDO entity) {
        return fromEntity(entity, null);
    }

    public static RatingReviewDTO fromEntity(UserRatingDO entity, Long currentUserId) {
        if (entity == null) return null;

        String reviewerId = null;
        String reviewerName = null;
        String reviewerDesignation = null;
        String reviewerImg = null;
        boolean myRev = false;

        if (entity.getRatedByUserDO() != null) {
            reviewerId = HashIdUtil.encode(entity.getRatedByUserDO().getUserId());
            reviewerName = entity.getRatedByUserDO().getFullName();
            reviewerDesignation = entity.getRatedByUserDO().getJobProfileName();
            reviewerImg = entity.getRatedByUserDO().getProfileImageUrl();
            try {
                if (reviewerImg != null && !reviewerImg.isBlank()) {
                    String signed = AWSS3Utils.getS3DownloadUrl(reviewerImg);
                    if (signed != null) {
                        reviewerImg = signed;
                    }
                }
            } catch (Exception ignored) {
            }

            if (currentUserId != null && currentUserId.equals(entity.getRatedByUserDO().getUserId())) {
                myRev = true;
            }
        }

        return RatingReviewDTO.builder()
                .ratingId(HashIdUtil.encode(entity.getUserRatingId()))
                .ratingValue(entity.getRatingValue())
                .userRemark(entity.getUserRemark())
                .reviewerUserId(reviewerId)
                .reviewerName(reviewerName)
                .reviewerDesignation(reviewerDesignation)
                .reviewerProfileImageUrl(reviewerImg)
                .createdTime(entity.getCreatedTime())
                .isMyReview(myRev)
                .verifiedSession(entity.isVerifiedSession())
                .sessionId(entity.getLiveSessionId() != null ? HashIdUtil.encode(entity.getLiveSessionId()) : null)
                .build();
    }
}
