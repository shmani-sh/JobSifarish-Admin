package com.jobSifarish.controller;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditLogItemDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.specification.criteria.AuditLogCriteria;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
@IsAdmin
@Tag(name = "Admin - Audit Log", description = "Who did what, when, from where, and why")
public class AuditLogController {

    private final AdminAuditService auditService;

    @Operation(summary = "Search the admin audit trail",
            description = "Filter by targetType (USER, PAYMENT, SESSION, ...), targetId, adminEmail or action. Newest first.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AuditLogItemDTO>>> search(
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String targetId,
            @RequestParam(required = false) String adminEmail,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        AuditLogCriteria criteria = new AuditLogCriteria(targetType, targetId, adminEmail, action);
        return ResponseEntity.ok(ApiResponse.page("Audit log retrieved", auditService.search(criteria, pageNo, noOfRecords)));
    }
}
