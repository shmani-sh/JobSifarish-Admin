package com.jobSifarish.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Table
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"ratedForUserDO", "ratedByUserDO"})
public class UserRatingDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long userRatingId;
	private String userRemark;
	private double ratingValue;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO ratedForUserDO;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO ratedByUserDO;

	private Long createdTime;

	@Column(name = "live_session_id")
	private Long liveSessionId;

	@Column(name = "is_verified_session")
	@Builder.Default
	private boolean verifiedSession = true;
}
