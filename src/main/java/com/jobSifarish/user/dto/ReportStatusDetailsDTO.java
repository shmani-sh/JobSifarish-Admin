package com.jobSifarish.user.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportStatusDetailsDTO {
    private Long withdrawnTime;
    private String withdrawnBy; // "USER" or "ADMIN"
    private String withdrawnByName;
    private String withdrawnByDesignation;
    private String withdrawnReason;
}
