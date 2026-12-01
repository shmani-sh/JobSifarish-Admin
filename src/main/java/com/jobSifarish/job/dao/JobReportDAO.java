package com.jobSifarish.job.dao;

import com.jobSifarish.dao.projection.IdCount;
import com.jobSifarish.job.entity.JobReportDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface JobReportDAO extends JpaRepository<JobReportDO, Long>, JpaSpecificationExecutor<JobReportDO> {

    @Override
    @EntityGraph(attributePaths = {"jobReportedBy", "jobDO", "jobDO.userDO"})
    Page<JobReportDO> findAll(Specification<JobReportDO> spec, Pageable pageable);

    long countByStatus(String status);

    /** Columns: jobId, count. */
    @Query("select r.jobDO.jobId as entityId, count(r) as total from JobReportDO r where r.jobDO.jobId in :jobIds group by r.jobDO.jobId")
    List<IdCount> countByJobIds(@Param("jobIds") Collection<Long> jobIds);

    @Query("select r from JobReportDO r where r.jobDO.jobId = :jobId and r.status = 'ACTIVE'")
    List<JobReportDO> findActiveByJobId(@Param("jobId") Long jobId);
}
