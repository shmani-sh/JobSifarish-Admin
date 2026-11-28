package com.jobSifarish.user.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.ProjectDO;

import java.util.List;

@Repository
public interface ProjectDAO extends JpaRepository<ProjectDO, Long> {

	ProjectDO findByProjectId(Long projectId);

	@Query("SELECT p FROM ProjectDO p WHERE p.professionalDO.userDO.userId = :userId ORDER BY p.projectId DESC")
	List<ProjectDO> findByUserId(@Param("userId") Long userId);

	@Query("SELECT p FROM ProjectDO p WHERE p.professionalDO.professionalId = :expId AND p.professionalDO.userDO.userId = :userId ORDER BY p.projectId DESC")
	List<ProjectDO> findByExperienceIdAndUserId(@Param("expId") Long expId, @Param("userId") Long userId);
}
