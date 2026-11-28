package com.jobSifarish.job.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.jobSifarish.user.entity.UserDO;

@Entity
@Table(name = "job_bookmarkdo")
public class JobBookmarkDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long jobBookmarkId;

	private Long bookmarkTime;

	@ManyToOne
	private UserDO jobBookmarkBy;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "job_id")
	private JobDO jobDO;

	public Long getJobBookmarkId() {
		return jobBookmarkId;
	}

	public void setJobBookmarkId(Long jobBookmarkId) {
		this.jobBookmarkId = jobBookmarkId;
	}

	public Long getBookmarkTime() {
		return bookmarkTime;
	}

	public void setBookmarkTime(Long bookmarkTime) {
		this.bookmarkTime = bookmarkTime;
	}

	public UserDO getJobBookmarkBy() {
		return jobBookmarkBy;
	}

	public void setJobBookmarkBy(UserDO jobBookmarkBy) {
		this.jobBookmarkBy = jobBookmarkBy;
	}

	public JobDO getJobDO() {
		return jobDO;
	}

	public void setJobDO(JobDO jobDO) {
		this.jobDO = jobDO;
	}

	public JobBookmarkDO() {
		super();
	}

	public JobBookmarkDO(Long jobBookmarkId, Long bookmarkTime, UserDO jobBookmarkBy, JobDO jobDO) {
		super();
		this.jobBookmarkId = jobBookmarkId;
		this.bookmarkTime = bookmarkTime;
		this.jobBookmarkBy = jobBookmarkBy;
		this.jobDO = jobDO;
	}

	@Override
	public String toString() {
		return "JobBookmarkDO [jobBookmarkId=" + jobBookmarkId + ", bookmarkTime=" + bookmarkTime + ", jobBookmarkBy="
				+ jobBookmarkBy + ", jobDO=" + jobDO + "]";
	}

}
