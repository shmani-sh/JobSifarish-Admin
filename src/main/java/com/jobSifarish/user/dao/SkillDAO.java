package com.jobSifarish.user.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.jobSifarish.user.entity.SkillDO;

public interface SkillDAO extends JpaRepository<SkillDO, Long> {

	@Query("from SkillDO sd where lower(sd.skillName) like lower(concat('%' ,?1, '%'))")
	public Page<SkillDO> getSkillList(String skillName, Pageable pageable);
}
