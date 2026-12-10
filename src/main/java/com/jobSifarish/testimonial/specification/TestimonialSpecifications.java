package com.jobSifarish.testimonial.specification;

import com.jobSifarish.specification.SpecificationSupport;
import com.jobSifarish.testimonial.entity.PortalReviewDO;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
import jakarta.persistence.criteria.Join;
import org.springframework.data.jpa.domain.Specification;

/** Filters for the staff testimonial list. A null argument means "no filter". */
public final class TestimonialSpecifications {

    private TestimonialSpecifications() {
    }

    public static Specification<PortalReviewDO> matching(String keyword, Boolean visible, ReviewEditStatus editStatus,
                                                         SentimentLabel sentiment, Integer rating, Boolean mismatch) {
        return Specification.allOf(keyword(keyword), visible(visible), editStatus(editStatus),
                sentiment(sentiment), rating(rating), mismatch(mismatch));
    }

    /** Matches the title, the text, or the author's name or email. */
    public static Specification<PortalReviewDO> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return (root, q, cb) -> {
            Join<Object, Object> user = root.join("user");
            return SpecificationSupport.anyContainsIgnoreCase(cb, keyword,
                    root.get("title"), root.get("comment"), user.get("fullName"), user.get("emailAddress"));
        };
    }

    public static Specification<PortalReviewDO> visible(Boolean visible) {
        return visible == null ? null : (root, q, cb) -> cb.equal(root.get("visible"), visible);
    }

    /** NONE also matches rows written before the column existed (null). */
    public static Specification<PortalReviewDO> editStatus(ReviewEditStatus status) {
        if (status == null) {
            return null;
        }
        if (status == ReviewEditStatus.NONE) {
            return (root, q, cb) -> cb.or(cb.isNull(root.get("editStatus")), cb.equal(root.get("editStatus"), status));
        }
        return (root, q, cb) -> cb.equal(root.get("editStatus"), status);
    }

    public static Specification<PortalReviewDO> sentiment(SentimentLabel label) {
        return label == null ? null : (root, q, cb) -> cb.equal(root.get("sentimentLabel"), label);
    }

    public static Specification<PortalReviewDO> rating(Integer rating) {
        return rating == null ? null : (root, q, cb) -> cb.equal(root.get("rating"), rating);
    }

    public static Specification<PortalReviewDO> mismatch(Boolean mismatch) {
        if (mismatch == null) {
            return null;
        }
        return mismatch
                ? (root, q, cb) -> cb.isTrue(root.get("sentimentMismatch"))
                : (root, q, cb) -> cb.or(cb.isNull(root.get("sentimentMismatch")), cb.isFalse(root.get("sentimentMismatch")));
    }
}
