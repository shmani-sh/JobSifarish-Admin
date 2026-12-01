package com.jobSifarish.audit;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AuditLogItemDTO {
    private Long id;
    private Long adminUserId;
    private String adminEmail;
    private String adminRole;
    private String action;
    private String targetType;
    private String targetId;
    private String beforeState;
    private String afterState;
    private String remarks;
    private String ipAddress;
    private Long createdAt;

    public static AuditLogItemDTO from(AdminAuditLogDO e) {
        return AuditLogItemDTO.builder()
                .id(e.getId())
                .adminUserId(e.getAdminUserId())
                .adminEmail(e.getAdminEmail())
                .adminRole(e.getAdminRole())
                .action(e.getAction())
                .targetType(e.getTargetType())
                .targetId(e.getTargetId())
                .beforeState(e.getBeforeState())
                .afterState(e.getAfterState())
                .remarks(e.getRemarks())
                .ipAddress(e.getIpAddress())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
