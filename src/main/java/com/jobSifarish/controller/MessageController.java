package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.message.dto.AdminMessageDTO;
import com.jobSifarish.service.MessageAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsCompliance;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/messages")
@RequiredArgsConstructor
@IsCompliance
@Tag(name = "Admin - Messages", description = "Investigative access to one conversation at a time (ADMIN and COMPLIANCE); every access is audited")
public class MessageController {

    private final MessageAuditService messageAuditService;

    @Operation(summary = "Read one conversation for an investigation",
            description = "Give conversationId, or userA + userB (encrypted id, numeric id or email). "
                    + "reason (min 10 chars) is required; caseReference can link a report/dispute id.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminMessageDTO>>> getMessages(
            @RequestParam(required = false) String conversationId,
            @RequestParam(required = false) String userA,
            @RequestParam(required = false) String userB,
            @Parameter(description = "Why this conversation is being read") @RequestParam String reason,
            @Parameter(description = "Related report / dispute id") @RequestParam(required = false) String caseReference,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Messages retrieved (access recorded in audit log)",
                messageAuditService.getMessages(conversationId, userA, userB, reason, caseReference, pageNo, noOfRecords)));
    }
}
