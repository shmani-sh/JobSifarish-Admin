package com.jobSifarish.job.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.jobSifarish.job.entity.JobBookmarkDO;
import com.jobSifarish.job.entity.JobDO;

public interface JobBookmarkDAO extends JpaRepository<JobBookmarkDO, Long> {

	@Query("from JobBookmarkDO jbd where jbd.jobBookmarkBy.userId in (?1) order by jbd.bookmarkTime desc")
	public Page<JobBookmarkDO> getJobBookmarkDOListByUser(Long userId, Pageable pageable);

	@Query("from JobBookmarkDO jbd where jbd.jobDO.jobId in (?1) order by jbd.bookmarkTime desc")
	public Page<JobBookmarkDO> getJobBookmarkDOListByJobId(Long jobId, Pageable pageable);

	@Query("from JobBookmarkDO jbd where jbd.jobBookmarkBy.emailAddress in (?1) order by jbd.bookmarkTime desc")
	public Page<JobBookmarkDO> findByEmailAddress(String userEmail, Pageable pageRequest);

	@Query("from JobBookmarkDO jrd where jrd.jobBookmarkBy.userId in (?1) and jrd.jobDO in (?2) ")
	public JobBookmarkDO checkIsAlreadyBookmarked(Long userId, JobDO jobDO);

}
