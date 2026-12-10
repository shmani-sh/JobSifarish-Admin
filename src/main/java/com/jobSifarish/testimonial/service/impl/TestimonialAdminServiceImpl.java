package com.jobSifarish.testimonial.service.impl;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.testimonial.dao.PortalReviewDAO;
import com.jobSifarish.testimonial.dto.TestimonialAdminDTO;
import com.jobSifarish.testimonial.dto.TestimonialEditDecisionRequest;
import com.jobSifarish.testimonial.dto.TestimonialVisibilityRequest;
import com.jobSifarish.testimonial.entity.PortalReviewDO;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
import com.jobSifarish.testimonial.service.TestimonialAdminService;
import com.jobSifarish.testimonial.specification.TestimonialSpecifications;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff moderation of portal testimonials: list, hide/show, approve or reject edit requests, delete. */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestimonialAdminServiceImpl implements TestimonialAdminService {

    private final PortalReviewDAO portalReviewDAO;
    private final AdminAuditService adminAuditService;

    @Override
    @Transactional(readOnly = true)
    public Page<TestimonialAdminDTO> list(String keyword, Boolean visible, ReviewEditStatus editStatus,
                                          SentimentLabel sentiment, Integer rating, Boolean mismatch,
                                          int pageNo, int noOfRecords) {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw BusinessException.badRequest("rating must be between 1 and 5");
        }
        // Pending edit requests: oldest request first, so nothing waits forever. Otherwise newest testimonial first.
        Sort sort = editStatus == ReviewEditStatus.REQUESTED
                ? Sort.by(Sort.Direction.ASC, "editRequestedAt").and(Sort.by(Sort.Direction.ASC, "reviewId"))
                : Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "reviewId"));
        return portalReviewDAO.findAll(
                        TestimonialSpecifications.matching(keyword, visible, editStatus, sentiment, rating, mismatch),
                        Paging.of(pageNo, noOfRecords, 20, sort))
                .map(TestimonialAdminDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public TestimonialAdminDTO get(String reviewId) {
        return TestimonialAdminDTO.fromEntity(portalReviewDAO.findById(resolveId(reviewId))
                .orElseThrow(() -> BusinessException.notFound("Testimonial not found")));
    }

    @Override
    @Transactional
    public TestimonialAdminDTO setVisibility(String reviewId, TestimonialVisibilityRequest request) {
        PortalReviewDO review = loadForUpdate(reviewId);
        boolean show = Boolean.TRUE.equals(request.getVisible());
        if (review.isVisible() == show) {
            throw BusinessException.conflict(show ? "Testimonial is already visible" : "Testimonial is already hidden");
        }
        String reason = clean(request.getReason());
        if (!show && reason == null) {
            throw BusinessException.badRequest("A reason is required to hide a testimonial (the author can see it)");
        }

        Object before = AdminAuditService.snapshot("visible", review.isVisible(), "hiddenReason", review.getHiddenReason());
        review.setVisible(show);
        review.setHiddenReason(show ? null : reason);
        review.setHiddenAt(show ? null : System.currentTimeMillis());
        portalReviewDAO.save(review);

        adminAuditService.record(show ? "TESTIMONIAL_SHOWN" : "TESTIMONIAL_HIDDEN", AuditTarget.TESTIMONIAL,
                review.getReviewId(), before,
                AdminAuditService.snapshot("visible", show, "hiddenReason", review.getHiddenReason()), reason);
        return TestimonialAdminDTO.fromEntity(review);
    }

    @Override
    @Transactional
    public TestimonialAdminDTO decideEditRequest(String reviewId, TestimonialEditDecisionRequest request) {
        PortalReviewDO review = loadForUpdate(reviewId);
        if (review.effectiveEditStatus() != ReviewEditStatus.REQUESTED) {
            throw BusinessException.conflict("There is no pending edit request for this testimonial");
        }
        boolean approve = Boolean.TRUE.equals(request.getApprove());
        String remarks = clean(request.getRemarks());
        if (!approve && remarks == null) {
            throw BusinessException.badRequest("Remarks are required to reject an edit request (the author can see them)");
        }

        Object before = AdminAuditService.snapshot("editStatus", review.effectiveEditStatus());
        review.setEditStatus(approve ? ReviewEditStatus.APPROVED : ReviewEditStatus.REJECTED);
        review.setEditAdminRemarks(remarks);
        review.setEditReviewedAt(System.currentTimeMillis());
        portalReviewDAO.save(review);

        adminAuditService.record(approve ? "TESTIMONIAL_EDIT_APPROVED" : "TESTIMONIAL_EDIT_REJECTED",
                AuditTarget.TESTIMONIAL, review.getReviewId(), before,
                AdminAuditService.snapshot("editStatus", review.getEditStatus(),
                        "editRequestReason", review.getEditRequestReason()),
                remarks);
        return TestimonialAdminDTO.fromEntity(review);
    }

    @Override
    @Transactional
    public void delete(String reviewId, String reason) {
        String cleanReason = clean(reason);
        if (cleanReason == null) {
            throw BusinessException.badRequest("A reason is required to delete a testimonial");
        }
        PortalReviewDO review = loadForUpdate(reviewId);
        // The audit entry keeps the full content, since the row itself is gone after this.
        Object before = AdminAuditService.snapshot(
                "authorUserId", review.getUser() != null ? review.getUser().getUserId() : null,
                "rating", review.getRating(),
                "title", review.getTitle(),
                "comment", review.getComment(),
                "createdAt", review.getCreatedAt(),
                "visible", review.isVisible(),
                "sentimentLabel", review.getSentimentLabel());
        Long id = review.getReviewId();
        portalReviewDAO.delete(review);
        adminAuditService.record("TESTIMONIAL_DELETED", AuditTarget.TESTIMONIAL, id, before, null, cleanReason);
        log.info("Testimonial {} deleted by staff", id);
    }

    private PortalReviewDO loadForUpdate(String reviewId) {
        return portalReviewDAO.findByIdForUpdate(resolveId(reviewId))
                .orElseThrow(() -> BusinessException.notFound("Testimonial not found"));
    }

    private static Long resolveId(String reviewId) {
        Long id = HashIdUtil.decodeOrParse(HashIdUtil.IdType.GENERIC, reviewId);
        if (id == null) {
            throw BusinessException.notFound("Testimonial not found");
        }
        return id;
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
