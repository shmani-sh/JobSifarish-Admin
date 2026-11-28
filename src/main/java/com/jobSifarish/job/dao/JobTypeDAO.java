package com.jobSifarish.job.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.job.entity.JobTypeDO;

@Repository
public interface JobTypeDAO extends JpaRepository<JobTypeDO, Long> {

	@Query("select distinct jdt.jobType from JobTypeDO jdt")
	public List<String> getUniqueJobTypeList();

	@Query("delete from JobTypeDO jdt where jdt.jobDO.jobId in (?1)")
	public void deleteJobTypeByJobId(Long jobId);
}
