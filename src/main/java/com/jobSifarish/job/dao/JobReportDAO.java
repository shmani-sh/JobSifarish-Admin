package com.jobSifarish.job.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jobSifarish.job.entity.JobReportDO;

public interface JobReportDAO extends JpaRepository<JobReportDO, Long> {

    @Query("from JobReportDO jrd where jrd.jobReportedBy.userId = :userId order by jrd.reportedTime desc")
    Page<JobReportDO> getJobReportedListByUser(@Param("userId") Long userId, Pageable pageable);

    @Query("from JobReportDO jrd where jrd.jobDO.jobId = :jobId order by jrd.reportedTime desc")
    Page<JobReportDO> getJobReportedListByJobId(@Param("jobId") Long jobId, Pageable pageable);

    @Query("from JobReportDO jrd where jrd.jobReportedBy.userId = :userId and jrd.jobDO.jobId = :jobId")
    JobReportDO checkIsAlreadyReported(@Param("userId") Long userId, @Param("jobId") Long jobId);

    Page<JobReportDO> findAllByOrderByReportedTimeDesc(Pageable pageable);
}
