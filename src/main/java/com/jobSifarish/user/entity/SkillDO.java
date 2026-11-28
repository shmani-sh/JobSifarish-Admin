package com.jobSifarish.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Table
@Entity
public class SkillDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long skillId;
	private String skillName;

	public Long getSkillId() {
		return skillId;
	}

	public void setSkillId(Long skillId) {
		this.skillId = skillId;
	}

	public String getSkillName() {
		return skillName;
	}

	public void setSkillName(String skillName) {
		this.skillName = skillName;
	}

	public SkillDO() {
		super();
	}

	public SkillDO(Long skillId, String skillName) {
		super();
		this.skillId = skillId;
		this.skillName = skillName;
	}

	@Override
	public String toString() {
		return "SkillDO [skillId=" + skillId + ", skillName=" + skillName + "]";
	}

}
