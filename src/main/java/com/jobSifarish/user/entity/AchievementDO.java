package com.jobSifarish.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.jobSifarish.user.entity.UserDO;

/*
 * 
 * @author Manish (25/August/2020)
 * 
 */

@Table
@Entity
public class AchievementDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long achievementId;

	@Column(length = 3000, nullable = false)
	private String achievement;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO;

	public Long getAchievementId() {
		return achievementId;
	}

	public void setAchievementId(Long achievementId) {
		this.achievementId = achievementId;
	}

	public String getAchievement() {
		return achievement;
	}

	public void setAchievement(String achievement) {
		this.achievement = achievement;
	}

	public UserDO getUserDO() {
		return userDO;
	}

	public void setUserDO(UserDO userDO) {
		this.userDO = userDO;
	}

	public AchievementDO() {

	}

	public AchievementDO(Long achievementId, String achievement, UserDO userDO) {
		super();
		this.achievementId = achievementId;
		this.achievement = achievement;
		this.userDO = userDO;
	}

	@Override
	public String toString() {
		return "AchievementDO [achievementId=" + achievementId + ", achievement=" + achievement + ", userDO=" + userDO
				+ "]";
	}

}
