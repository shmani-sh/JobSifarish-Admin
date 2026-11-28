package com.jobSifarish.job.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.job.entity.ApplyJobDO;

@Repository
public interface ApplyJobDAO extends JpaRepository<ApplyJobDO, Long>, JpaSpecificationExecutor<ApplyJobDO> {

	List<ApplyJobDO> findByJobDO_JobId(Long jobId);

	Page<ApplyJobDO> findByJobDO_JobIdOrderByAppliedDateDesc(Long jobId, Pageable pageable);

	Page<ApplyJobDO> findByJobDO_JobIdAndStageOrderByAppliedDateDesc(Long jobId, ApplicationStage stage, Pageable pageable);

	List<ApplyJobDO> findByJobAppliedBy_UserIdOrderByAppliedDateDesc(Long userId);

	Page<ApplyJobDO> findByJobAppliedBy_UserIdOrderByAppliedDateDesc(Long userId, Pageable pageable);

	List<ApplyJobDO> findAllByOrderByAppliedDateDesc();

	Page<ApplyJobDO> findAllByOrderByAppliedDateDesc(Pageable pageable);

	Optional<ApplyJobDO> findByJobDO_JobIdAndJobAppliedBy_UserId(Long jobId, Long userId);

	long countByJobDO_JobId(Long jobId);

	long countByJobDO_JobIdAndStage(Long jobId, ApplicationStage stage);

	@Query("select ajd.jobDO.jobId FROM ApplyJobDO ajd WHERE ajd.jobAppliedBy.userId = ?1")
	List<Long> findAppliedJobIdsByUserId(Long userId);

	@Query("select count(ajd) FROM ApplyJobDO ajd WHERE ajd.jobAppliedBy.emailAddress in (?1)")
	public int appliedJobCount(String userName);

	@Query("FROM ApplyJobDO ajd WHERE ajd.jobAppliedBy.emailAddress in (?1)")
	public Page<ApplyJobDO> findAppliedJobByUser(String userName, Pageable pageRequest);

	@Query("select count(ajd) FROM ApplyJobDO ajd WHERE ajd.jobDO.jobId in (?1)")
	public int appliedJobUserCount(Long jobId);

	@Query("FROM ApplyJobDO ajd WHERE ajd.jobDO.jobId in (?1)")
	public Page<ApplyJobDO> findAppliedUserByJobId(Long jobId, Pageable pageRequest);

	@Query("FROM ApplyJobDO ajd WHERE ajd.jobDO.jobId in (?1) and ajd.jobAppliedBy.userId in (?2)")
	public ApplyJobDO getAppliedJobByUser(Long jobId, Long appliedByUserId);

}
