package com.jobSifarish.testimonial.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

/**
 * Testimonial of the JobSifarish portal, written by a user in the user backend (JobSifarish,
 * com.jobSifarish.review.entity.PortalReviewDO maps the same table). Staff hide, delete and approve edits here.
 * Table and columns are created by Flyway migration V7; keep this mapping, that migration and the user backend's
 * entity in step.
 */
@Entity
@Table(name = "portal_review")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "user")
public class PortalReviewDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long reviewId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserDO user;

    @Column(name = "rating", nullable = false)
    private Integer rating;

    @Column(name = "title", length = 100)
    private String title;

    @Column(name = "comment", nullable = false, length = 1000)
    private String comment;

    @Builder.Default
    @Column(name = "visible", nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "edit_status", length = 20)
    private ReviewEditStatus editStatus;

    @Column(name = "edit_request_reason", length = 300)
    private String editRequestReason;

    @Column(name = "edit_requested_at")
    private Long editRequestedAt;

    @Column(name = "edit_reviewed_at")
    private Long editReviewedAt;

    @Column(name = "edit_admin_remarks", length = 300)
    private String editAdminRemarks;

    @Column(name = "edit_count")
    private Integer editCount;

    @Column(name = "hidden_reason", length = 300)
    private String hiddenReason;

    @Column(name = "hidden_at")
    private Long hiddenAt;

    @Column(name = "sentiment_score")
    private Double sentimentScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "sentiment_label", length = 20)
    private SentimentLabel sentimentLabel;

    @Column(name = "sentiment_mismatch")
    private Boolean sentimentMismatch;

    public ReviewEditStatus effectiveEditStatus() {
        return editStatus != null ? editStatus : ReviewEditStatus.NONE;
    }
}
