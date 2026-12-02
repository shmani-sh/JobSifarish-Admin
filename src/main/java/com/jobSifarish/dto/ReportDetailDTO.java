package com.jobSifarish.dto;

import com.jobSifarish.user.dto.DiscussionMessageDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDetailDTO {
    private String reportId;
    private String reporterUserId;
    private String reporterName;
    private String reporterEmail;
    private String reportedUserId;
    private String reportedUserName;
    private String reportedUserEmail;
    private int reportedUserTotalReportsReceived;
    private Double reportedUserRating;
    private String reportedUserStatus;
    private Long liveSessionId;
    private String reportType;
    private String reportComment;
    private Long reportTime;
    private String status;
    private String withdrawnTime;
    private String withdrawnBy;
    private String withdrawnByName;
    private String withdrawnReason;
    private String resolutionAction;
    private String resolutionRemarks;
    private String resolvedBy;
    private Long resolvedTime;
    private List<DiscussionMessageDTO> discussionMessages;
}
