package com.jobSifarish.user.dao;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.EducationDetailDO;

/*
 * @Author Manish
  @ 12/March/2021
 */

@Repository
public interface EducationDAO extends JpaRepository<EducationDetailDO, Long> {

	public EducationDetailDO findByEducationId(Long educationId);

	@Query("FROM EducationDetailDO ed WHERE ed.userDO in ("
			+ "select ud from UserDO ud where emailAddress =?1) order by sessionStart desc")
	public List<EducationDetailDO> findByEmailAddress(String userName);

	@Query("SELECT e.userDO.userId, e.schoolName FROM EducationDetailDO e WHERE e.userDO.userId IN (:userIds) AND e.schoolName IS NOT NULL")
	List<Object[]> findSchoolsByUserIds(@Param("userIds") Collection<Long> userIds);
}
