package com.jobSifarish.job.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.user.entity.UserDO;

@Repository
public interface JobDAO extends JpaRepository<JobDO, Long>, JpaSpecificationExecutor<JobDO> {
    long countByStatus(com.jobSifarish.enums.JobStatus status);


	Page<JobDO> findByUserDO_UserIdOrderByPostDateDesc(Long userId, Pageable pageable);

	Page<JobDO> findByUserDO_UserIdAndStatusOrderByPostDateDesc(Long userId, JobStatus status, Pageable pageable);

	long countByUserDO_UserIdAndStatus(Long userId, JobStatus status);

	@Query("FROM JobDO jd WHERE jd.userDO in ("
			+ "select ud from UserDO ud where emailAddress =?1) order by jd.postDate desc")
	public Page<JobDO> findByEmailAddress(String name, Pageable pageRequest);

	@Query("SELECT count(jd) FROM JobDO jd WHERE jd.userDO in (select ud from UserDO ud where emailAddress =?1)")
	public int findByEmailAddressCount(String name);

	@Query("FROM JobDO jd order by jd.postDate desc")
	public List<JobDO> getAllJobs();

	@Query("FROM JobDO jd where jd.jobId =?1")
	public JobDO getJobById(Long jobId);

	@Query(nativeQuery = true, value = "call customQueryProcedure(:customQuery)")
	public List<Object[]> getJobListFromAdvFilter(String customQuery);

	@Query(nativeQuery = true, value = "call customQueryProcedure(:customQuery)")
	public int getJobCountFromAdvFilter(String customQuery);

	@Query("SELECT jd.jobStreams, count(jd.jobId) FROM JobDO jd GROUP BY jd.jobStreams")
	public List<Object[]> getJobStreamList();

	@Query("FROM UserDO ud WHERE ud.userId in (select jd.userDO.userId from JobDO jd)")
	public List<UserDO> getJobUserList();

	@Query("delete from JobDO jdd where jdd.jobId in (?1)")
	public void deleteJobById(Long jobId);

}
