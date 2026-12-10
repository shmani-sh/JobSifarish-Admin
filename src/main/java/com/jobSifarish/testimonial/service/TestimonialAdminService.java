package com.jobSifarish.testimonial.service;

import com.jobSifarish.testimonial.dto.TestimonialAdminDTO;
import com.jobSifarish.testimonial.dto.TestimonialEditDecisionRequest;
import com.jobSifarish.testimonial.dto.TestimonialVisibilityRequest;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
import org.springframework.data.domain.Page;

public interface TestimonialAdminService {

    Page<TestimonialAdminDTO> list(String keyword, Boolean visible, ReviewEditStatus editStatus, SentimentLabel sentiment,
                                   Integer rating, Boolean mismatch, int pageNo, int noOfRecords);

    TestimonialAdminDTO get(String reviewId);

    TestimonialAdminDTO setVisibility(String reviewId, TestimonialVisibilityRequest request);

    TestimonialAdminDTO decideEditRequest(String reviewId, TestimonialEditDecisionRequest request);

    void delete(String reviewId, String reason);
}
