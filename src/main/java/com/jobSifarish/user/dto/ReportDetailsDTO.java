package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDetailsDTO {
    private String reportId;
    private String type;
    private String comment;
    private Long reportTime;
    private String status; // "ACTIVE", "WITHDRAWN", "RESOLVED"
    private String reportedByName;
    private String reportedByDesignation;
    private String reportedToUserId;
    private String reportedToUserName;
    private String reportedToUserDesignation;
    private ReportStatusDetailsDTO statusDetails;

    public static ReportDetailsDTO fromEntity(ReportUserDO entity, boolean maskReporterIdentity) {
        if (entity == null) return null;

        String reporterName = null;
        String reporterDesignation = null;

        if (entity.getReportedByUserDO() != null) {
            if (maskReporterIdentity) {
                reporterName = "Confidential";
                reporterDesignation = "JobSifarish User";
            } else {
                reporterName = entity.getReportedByUserDO().getFullName();
                reporterDesignation = entity.getReportedByUserDO().getJobProfileName();
            }
        }

        String reportedToId = null;
        String reportedToName = null;
        String reportedToDesignation = null;

        if (entity.getReportedToUserDO() != null) {
            reportedToId = HashIdUtil.encode(entity.getReportedToUserDO().getUserId());
            reportedToName = entity.getReportedToUserDO().getFullName();
            reportedToDesignation = entity.getReportedToUserDO().getJobProfileName();
        }

        ReportStatusDetailsDTO statusDTO = null;
        if ("WITHDRAWN".equalsIgnoreCase(entity.getStatus())) {
            statusDTO = ReportStatusDetailsDTO.builder()
                    .withdrawnTime(entity.getWithdrawnTime())
                    .withdrawnBy(entity.getWithdrawnBy())
                    .withdrawnByName(maskReporterIdentity && "USER".equalsIgnoreCase(entity.getWithdrawnBy()) ? "Confidential" : entity.getWithdrawnByName())
                    .withdrawnByDesignation(maskReporterIdentity && "USER".equalsIgnoreCase(entity.getWithdrawnBy()) ? "JobSifarish User" : entity.getWithdrawnByDesignation())
                    .withdrawnReason(entity.getWithdrawnReason())
                    .build();
        }

        return ReportDetailsDTO.builder()
                .reportId(HashIdUtil.encode(entity.getReportUserId()))
                .type(entity.getReportType())
                .comment(entity.getReportComment())
                .reportTime(entity.getReportTime())
                .status(entity.getStatus())
                .reportedByName(reporterName)
                .reportedByDesignation(reporterDesignation)
                .reportedToUserId(reportedToId)
                .reportedToUserName(reportedToName)
                .reportedToUserDesignation(reportedToDesignation)
                .statusDetails(statusDTO)
                .build();
    }
}
