package com.jobSifarish.job.dao;

import com.jobSifarish.dao.projection.IdCount;
import com.jobSifarish.job.entity.ApplyJobDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ApplyJobDAO extends JpaRepository<ApplyJobDO, Long>, JpaSpecificationExecutor<ApplyJobDO> {

	@EntityGraph(attributePaths = {"jobAppliedBy"})
	Page<ApplyJobDO> findByJobDO_JobIdOrderByAppliedDateDesc(Long jobId, Pageable pageable);

	long countByJobDO_JobId(Long jobId);

	long countByJobAppliedBy_UserId(Long userId);

	/** Columns: jobId, count. */
	@Query("select a.jobDO.jobId as entityId, count(a) as total from ApplyJobDO a where a.jobDO.jobId in :jobIds group by a.jobDO.jobId")
	List<IdCount> countByJobIds(@Param("jobIds") Collection<Long> jobIds);
}
