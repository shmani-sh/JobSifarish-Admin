package com.jobSifarish.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Table(name = "skill_setdo")
@Entity
public class SkillSetDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long skillRefrenceId;
	private Long skillId;
	private String skill;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO;

	public Long getSkillId() {
		return skillId;
	}

	public void setSkillId(Long skillId) {
		this.skillId = skillId;
	}

	public String getSkill() {
		return skill;
	}

	public void setSkill(String skill) {
		this.skill = skill;
	}

	public UserDO getUserDO() {
		return userDO;
	}

	public void setUserDO(UserDO userDO) {
		this.userDO = userDO;
	}

	public Long getSkillRefrenceId() {
		return skillRefrenceId;
	}

	public void setSkillRefrenceId(Long skillRefrenceId) {
		this.skillRefrenceId = skillRefrenceId;
	}

	public SkillSetDO() {
		super();
	}

	public SkillSetDO(Long skillRefrenceId, Long skillId, String skill, UserDO userDO) {
		super();
		this.skillRefrenceId = skillRefrenceId;
		this.skillId = skillId;
		this.skill = skill;
		this.userDO = userDO;
	}

	@Override
	public String toString() {
		return "SkillSetDO [skillRefrenceId=" + skillRefrenceId + ", skillId=" + skillId + ", skill=" + skill
				+ ", userDO=" + userDO + "]";
	}

}