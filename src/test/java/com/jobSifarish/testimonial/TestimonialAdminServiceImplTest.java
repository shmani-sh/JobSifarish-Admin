package com.jobSifarish.testimonial;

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
import com.jobSifarish.testimonial.service.impl.TestimonialAdminServiceImpl;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TestimonialAdminServiceImplTest {

    private final PortalReviewDAO dao = mock(PortalReviewDAO.class);
    private final AdminAuditService audit = mock(AdminAuditService.class);
    private TestimonialAdminServiceImpl service;
    private PortalReviewDO review;

    @BeforeEach
    void setUp() {
        service = new TestimonialAdminServiceImpl(dao, audit);
        UserDO author = new UserDO();
        author.setUserId(7L);
        author.setFullName("Asha Rao");
        author.setEmailAddress("asha@example.com");
        review = PortalReviewDO.builder()
                .reviewId(42L).user(author).rating(5).title("Great").comment("Excellent portal, loved it")
                .visible(true).createdAt(1_700_000_000_000L).editStatus(ReviewEditStatus.NONE).editCount(0)
                .sentimentScore(0.9).sentimentLabel(SentimentLabel.POSITIVE).sentimentMismatch(false)
                .build();
        when(dao.findByIdForUpdate(42L)).thenReturn(Optional.of(review));
        when(dao.findById(42L)).thenReturn(Optional.of(review));
    }

    private static HttpStatus status(Throwable t) {
        return ((BusinessException) t).getStatus();
    }

    @Test
    void acceptsHashedOrRawId_unknownIs404() {
        assertThat(service.get(HashIdUtil.encode(HashIdUtil.IdType.GENERIC, 42L)).getAuthorEmail()).isEqualTo("asha@example.com");
        assertThat(service.get("42").getSentimentLabel()).isEqualTo(SentimentLabel.POSITIVE);
        assertThatThrownBy(() -> service.get("not-an-id")).isInstanceOf(BusinessException.class)
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.get("999")).isInstanceOf(BusinessException.class);
    }

    @Test
    void hideNeedsReason_andIsAudited() {
        assertThatThrownBy(() -> service.setVisibility("42", new TestimonialVisibilityRequest(false, "  ")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(review.isVisible()).isTrue();

        TestimonialAdminDTO dto = service.setVisibility("42", new TestimonialVisibilityRequest(false, " Shares a phone number "));
        assertThat(dto.isVisible()).isFalse();
        assertThat(review.getHiddenReason()).isEqualTo("Shares a phone number");
        assertThat(review.getHiddenAt()).isNotNull();
        verify(audit).record(eq("TESTIMONIAL_HIDDEN"), eq(AuditTarget.TESTIMONIAL), eq(42L), any(), any(), eq("Shares a phone number"));

        assertThatThrownBy(() -> service.setVisibility("42", new TestimonialVisibilityRequest(false, "again")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.CONFLICT));

        service.setVisibility("42", new TestimonialVisibilityRequest(true, null));
        assertThat(review.isVisible()).isTrue();
        assertThat(review.getHiddenReason()).isNull();
        verify(audit).record(eq("TESTIMONIAL_SHOWN"), eq(AuditTarget.TESTIMONIAL), eq(42L), any(), any(), isNull());
    }

    @Test
    void editDecision_onlyForPendingRequest() {
        assertThatThrownBy(() -> service.decideEditRequest("42", new TestimonialEditDecisionRequest(true, null)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.CONFLICT));

        review.setEditStatus(ReviewEditStatus.REQUESTED);
        review.setEditRequestReason("Typo");
        TestimonialAdminDTO dto = service.decideEditRequest("42", new TestimonialEditDecisionRequest(true, "OK"));
        assertThat(dto.getEditStatus()).isEqualTo(ReviewEditStatus.APPROVED);
        assertThat(review.getEditReviewedAt()).isNotNull();
        verify(audit).record(eq("TESTIMONIAL_EDIT_APPROVED"), eq(AuditTarget.TESTIMONIAL), eq(42L), any(), any(), eq("OK"));

        assertThatThrownBy(() -> service.decideEditRequest("42", new TestimonialEditDecisionRequest(false, "no")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.CONFLICT)); // already approved
    }

    @Test
    void rejectNeedsRemarks() {
        review.setEditStatus(ReviewEditStatus.REQUESTED);
        assertThatThrownBy(() -> service.decideEditRequest("42", new TestimonialEditDecisionRequest(false, null)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(review.getEditStatus()).isEqualTo(ReviewEditStatus.REQUESTED);

        service.decideEditRequest("42", new TestimonialEditDecisionRequest(false, "Rating change not allowed"));
        assertThat(review.getEditStatus()).isEqualTo(ReviewEditStatus.REJECTED);
        assertThat(review.getEditAdminRemarks()).isEqualTo("Rating change not allowed");
    }

    @Test
    void legacyNullEditStatusCountsAsNone() {
        review.setEditStatus(null);
        assertThatThrownBy(() -> service.decideEditRequest("42", new TestimonialEditDecisionRequest(true, null)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.CONFLICT));
        assertThat(service.get("42").getEditStatus()).isEqualTo(ReviewEditStatus.NONE);
    }

    @Test
    void deleteNeedsReason_andAuditKeepsContent() {
        assertThatThrownBy(() -> service.delete("42", " "))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(dao, never()).delete(any(PortalReviewDO.class));

        service.delete("42", "Abusive language");
        verify(dao).delete(review);
        verify(audit).record(eq("TESTIMONIAL_DELETED"), eq(AuditTarget.TESTIMONIAL), eq(42L),
                argThat(before -> before.toString().contains("Excellent portal, loved it")), isNull(), eq("Abusive language"));
    }

    @Test
    void invalidRatingFilter_is400() {
        assertThatThrownBy(() -> service.list(null, null, null, null, 6, null, 1, 20))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
