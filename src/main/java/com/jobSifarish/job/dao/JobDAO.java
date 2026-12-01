package com.jobSifarish.job.dao;

import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.entity.JobDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface JobDAO extends JpaRepository<JobDO, Long>, JpaSpecificationExecutor<JobDO> {

    @Override
    @EntityGraph(attributePaths = {"userDO"})
    Page<JobDO> findAll(Specification<JobDO> spec, Pageable pageable);

    long countByStatus(JobStatus status);

    long countByUserDO_UserId(Long userId);
}
