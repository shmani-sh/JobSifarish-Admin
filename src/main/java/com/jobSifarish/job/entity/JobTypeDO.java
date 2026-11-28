package com.jobSifarish.job.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Table(name = "job_typedo")
@Entity
public class JobTypeDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long jobTypeId;
	private String jobType;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "job_id")
	private JobDO jobDO;

	public Long getJobTypeId() {
		return jobTypeId;
	}

	public void setJobTypeId(Long jobTypeId) {
		this.jobTypeId = jobTypeId;
	}

	public String getJobType() {
		return jobType;
	}

	public void setJobType(String jobType) {
		this.jobType = jobType;
	}

	public JobDO getJobDO() {
		return jobDO;
	}

	public void setJobDO(JobDO jobDO) {
		this.jobDO = jobDO;
	}

	public JobTypeDO(Long jobTypeId, String jobType, JobDO jobDO) {
		super();
		this.jobTypeId = jobTypeId;
		this.jobType = jobType;
		this.jobDO = jobDO;
	}

	public JobTypeDO() {

	}

	@Override
	public String toString() {
		return "JobTypeDO [jobTypeId=" + jobTypeId + ", jobType=" + jobType + ", jobDO=" + jobDO + "]";
	}
}
