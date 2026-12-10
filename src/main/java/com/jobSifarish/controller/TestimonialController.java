package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import com.jobSifarish.testimonial.dto.TestimonialAdminDTO;
import com.jobSifarish.testimonial.dto.TestimonialEditDecisionRequest;
import com.jobSifarish.testimonial.dto.TestimonialVisibilityRequest;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
import com.jobSifarish.testimonial.service.TestimonialAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/testimonial")
@RequiredArgsConstructor
@Tag(name = "Admin - Testimonials", description = "Moderate portal testimonials: hide, approve edits, delete")
public class TestimonialController {

    private final TestimonialAdminService testimonialAdminService;

    @Operation(summary = "List testimonials",
            description = "Newest first; with editStatus=REQUESTED the oldest pending request comes first. "
                    + "All filters are optional.")
    @GetMapping
    @IsSupport
    public ResponseEntity<ApiResponse<List<TestimonialAdminDTO>>> list(
            @Parameter(description = "Matches title, text, author name or email") @RequestParam(required = false) String query,
            @RequestParam(required = false) Boolean visible,
            @RequestParam(required = false) ReviewEditStatus editStatus,
            @RequestParam(required = false) SentimentLabel sentiment,
            @RequestParam(required = false) Integer rating,
            @Parameter(description = "true = stars and text disagree") @RequestParam(required = false) Boolean mismatch,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Testimonials retrieved",
                testimonialAdminService.list(query, visible, editStatus, sentiment, rating, mismatch, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get a testimonial")
    @GetMapping("/{reviewId}")
    @IsSupport
    public ResponseEntity<ApiResponse<TestimonialAdminDTO>> get(@PathVariable String reviewId) {
        return ResponseEntity.ok(ApiResponse.success("Testimonial retrieved", testimonialAdminService.get(reviewId)));
    }

    @Operation(summary = "Hide or show a testimonial",
            description = "visible=false hides it from the public list (reason required, the author sees it).")
    @PatchMapping("/{reviewId}/visibility")
    @IsStaff
    public ResponseEntity<ApiResponse<TestimonialAdminDTO>> setVisibility(
            @PathVariable String reviewId, @Valid @RequestBody TestimonialVisibilityRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Testimonial visibility updated",
                testimonialAdminService.setVisibility(reviewId, request)));
    }

    @Operation(summary = "Approve or reject an edit request",
            description = "Approval lets the author edit once. Remarks are required on rejection and shown to the author.")
    @PatchMapping("/{reviewId}/edit-request")
    @IsStaff
    public ResponseEntity<ApiResponse<TestimonialAdminDTO>> decideEditRequest(
            @PathVariable String reviewId, @Valid @RequestBody TestimonialEditDecisionRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Edit request decided",
                testimonialAdminService.decideEditRequest(reviewId, request)));
    }

    @Operation(summary = "Delete a testimonial permanently",
            description = "Admin only. The author may then post a new one. The audit log keeps the deleted content.")
    @DeleteMapping("/{reviewId}")
    @IsAdmin
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable String reviewId,
            @Parameter(description = "Reason (required, audit log)") @RequestParam String reason) {
        testimonialAdminService.delete(reviewId, reason);
        return ResponseEntity.ok(ApiResponse.messageOnly("Testimonial deleted"));
    }
}
