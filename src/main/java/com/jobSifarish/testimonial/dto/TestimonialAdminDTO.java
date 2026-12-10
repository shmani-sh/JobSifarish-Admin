package com.jobSifarish.testimonial.dto;

import com.jobSifarish.testimonial.entity.PortalReviewDO;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Everything staff need to moderate a testimonial, including sentiment and the author's contact details. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestimonialAdminDTO {

    /** Same hashed ID the public user API shows; the admin endpoints also accept the raw number. */
    private String reviewId;
    private Integer rating;
    private String title;
    private String comment;
    private Long createdAt;
    private Long updatedAt;

    private String authorUserId;
    private String authorFullName;
    private String authorEmail;
    private boolean authorBlocked;

    private boolean visible;
    private String hiddenReason;
    private Long hiddenAt;

    private ReviewEditStatus editStatus;
    private String editRequestReason;
    private Long editRequestedAt;
    private String editAdminRemarks;
    private Long editReviewedAt;
    private int editCount;

    /** -1.0 (very negative) to +1.0 (very positive). */
    private Double sentimentScore;
    private SentimentLabel sentimentLabel;
    /** True when stars and text disagree, e.g. 5 stars with negative text: worth a look. */
    private boolean sentimentMismatch;

    public static TestimonialAdminDTO fromEntity(PortalReviewDO r) {
        UserDO u = r.getUser();
        return TestimonialAdminDTO.builder()
                .reviewId(HashIdUtil.encode(HashIdUtil.IdType.GENERIC, r.getReviewId()))
                .rating(r.getRating())
                .title(r.getTitle())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .authorUserId(u != null ? HashIdUtil.encodeUser(u.getUserId()) : null)
                .authorFullName(u != null ? u.getFullName() : null)
                .authorEmail(u != null ? u.getEmailAddress() : null)
                .authorBlocked(u != null && u.isUserBlocked())
                .visible(r.isVisible())
                .hiddenReason(r.getHiddenReason())
                .hiddenAt(r.getHiddenAt())
                .editStatus(r.effectiveEditStatus())
                .editRequestReason(r.getEditRequestReason())
                .editRequestedAt(r.getEditRequestedAt())
                .editAdminRemarks(r.getEditAdminRemarks())
                .editReviewedAt(r.getEditReviewedAt())
                .editCount(r.getEditCount() != null ? r.getEditCount() : 0)
                .sentimentScore(r.getSentimentScore())
                .sentimentLabel(r.getSentimentLabel())
                .sentimentMismatch(Boolean.TRUE.equals(r.getSentimentMismatch()))
                .build();
    }
}
