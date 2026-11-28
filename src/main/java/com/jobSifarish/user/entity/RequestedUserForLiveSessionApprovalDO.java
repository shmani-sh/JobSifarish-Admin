package com.jobSifarish.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "requestedUserDO")
public class RequestedUserForLiveSessionApprovalDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long requestedId;

	@OneToOne(fetch = FetchType.LAZY)
	private UserDO requestedUserDO;

	@Builder.Default
	@Column(length = 50)
	private String status = "PENDING";

	private Long requestedTime;

	private Long reviewedTime;

	private String reviewedByAdminEmail;

	@Column(length = 2000)
	private String remarks;

	private Double proposedRatePerMinute;
}