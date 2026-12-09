package com.jobSifarish.controller;

import com.jobSifarish.contact.dto.ContactUsDetailDTO;
import com.jobSifarish.contact.dto.ContactUsReplyRequestDTO;
import com.jobSifarish.contact.dto.ContactUsSummaryDTO;
import com.jobSifarish.contact.service.ContactUsAdminService;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/contact-us")
@RequiredArgsConstructor
@Tag(name = "Admin - Contact Us Support", description = "Inspect and reply to public Contact Us support inquiries")
public class ContactUsController {

    private final ContactUsAdminService contactUsAdminService;

    @Operation(summary = "List Contact Us inquiries",
            description = "Paginated 1-based list ordered newest first. Filter by keyword query or replied=true|false.")
    @GetMapping
    @IsSupport
    public ResponseEntity<ApiResponse<List<ContactUsSummaryDTO>>> listInquiries(
            @Parameter(description = "Keyword matching name, email, contact number, subject, or query")
            @RequestParam(required = false) String query,
            @Parameter(description = "Filter by reply status: true (replied), false (unreplied), or omit for all")
            @RequestParam(required = false) Boolean replied,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Contact inquiries retrieved",
                contactUsAdminService.listInquiries(query, replied, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get Contact Us inquiry details",
            description = "Returns full inquiry fields along with chronological replies.")
    @GetMapping("/{id}")
    @IsSupport
    public ResponseEntity<ApiResponse<ContactUsDetailDTO>> getInquiry(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Contact inquiry retrieved",
                contactUsAdminService.getInquiry(id)));
    }

    @Operation(summary = "Reply to a Contact Us inquiry",
            description = "Saves the reply to contact_us_replydo, emails the submitter when SMTP is configured, and writes an admin audit entry.")
    @PostMapping("/{id}/reply")
    @IsStaff
    public ResponseEntity<ApiResponse<ContactUsDetailDTO>> replyToInquiry(
            @PathVariable Long id,
            @Valid @RequestBody ContactUsReplyRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Reply sent",
                contactUsAdminService.replyToInquiry(id, request)));
    }
}
