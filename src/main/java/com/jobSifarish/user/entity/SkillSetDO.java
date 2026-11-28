package com.jobSifarish.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.user.entity.UserDO;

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

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "job_id")
	private JobDO jobDO;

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

	public JobDO getJobDO() {
		return jobDO;
	}

	public void setJobDO(JobDO jobDO) {
		this.jobDO = jobDO;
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

	public SkillSetDO(Long skillRefrenceId, Long skillId, String skill, UserDO userDO, JobDO jobDO) {
		super();
		this.skillRefrenceId = skillRefrenceId;
		this.skillId = skillId;
		this.skill = skill;
		this.userDO = userDO;
		this.jobDO = jobDO;
	}

	@Override
	public String toString() {
		return "SkillSetDO [skillRefrenceId=" + skillRefrenceId + ", skillId=" + skillId + ", skill=" + skill
				+ ", userDO=" + userDO + ", jobDO=" + jobDO + "]";
	}

}
