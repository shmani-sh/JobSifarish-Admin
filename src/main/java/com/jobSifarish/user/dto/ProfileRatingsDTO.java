package com.jobSifarish.user.dto;

import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileRatingsDTO {
    private double overAllRating;
    private long totalReviewsCount;
    private Boolean canReview; // true if visitor can write a review, false/null on own profile
    private Boolean hasReviewed; // true if visitor has already submitted a review
    @Builder.Default
    private List<RatingReviewDTO> topReviews = Collections.emptyList();
}
