package com.jobSifarish.user.entity;

import jakarta.persistence.*;
import lombok.*;

@Table(name = "report_userdo")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"reportedByUserDO", "reportedToUserDO"})
public class ReportUserDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long reportUserId;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO reportedByUserDO;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO reportedToUserDO;

	@Column(name = "live_session_id")
	private Long liveSessionId;

	private String reportType; // e.g. "HARASSMENT", "SPAM", "FAKE_PROFILE", "INAPPROPRIATE_CONTENT"
	private String reportComment;
	private Long reportTime;

	@Builder.Default
	private String status = "ACTIVE"; // "ACTIVE", "WITHDRAWN", "RESOLVED", "DISMISSED"

	private Long withdrawnTime;
	private String withdrawnBy; // "USER" or "ADMIN"
	private String withdrawnByName;
	private String withdrawnByDesignation;
	private String withdrawnReason;

	private String resolutionAction; // "DISMISSED", "RESOLVED", "WARNED", "SUSPENDED"
	private Long resolvedTime;
	private String resolvedBy;
	private String resolutionRemarks;
}
