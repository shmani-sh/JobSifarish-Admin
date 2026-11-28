package com.jobSifarish.user.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.SkillSetDO;

import java.util.Collection;
import java.util.List;

@Repository
public interface SkillSetDAO extends JpaRepository<SkillSetDO, Long> {

	@Query("delete from SkillSetDO ssd where ssd.userDO.userId in (?1)")
	public void deleteSkillByUserId(Long userId);

	@Query("delete from SkillSetDO ssd where ssd.jobDO.jobId in (?1)")
	public void deleteSkillByJobId(Long jobId);

	@Query("SELECT s.userDO.userId, s.skill FROM SkillSetDO s WHERE s.userDO.userId IN (:userIds) AND s.skill IS NOT NULL")
	List<Object[]> findSkillsByUserIds(@Param("userIds") Collection<Long> userIds);
}
