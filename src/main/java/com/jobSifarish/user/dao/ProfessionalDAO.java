package com.jobSifarish.user.dao;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.ProfessionalDO;

@Repository
public interface ProfessionalDAO extends JpaRepository<ProfessionalDO, Long> {

	ProfessionalDO findByProfessionalId(Long professionalId);

	@Query("FROM ProfessionalDO pd WHERE pd.userDO in ("
			+ "select ud from UserDO ud where emailAddress =?1) order by joinedFrom desc")
	List<ProfessionalDO> findByUser(String userName);

	@Query("SELECT p.userDO.userId, p.companyName FROM ProfessionalDO p WHERE p.userDO.userId IN (:userIds) AND p.companyName IS NOT NULL")
	List<Object[]> findCompaniesByUserIds(@Param("userIds") Collection<Long> userIds);

	@Query("SELECT p.userDO.userId, p.companyName, p.designation FROM ProfessionalDO p WHERE p.userDO.userId IN (:userIds) AND p.companyName IS NOT NULL")
	List<Object[]> findExperiencesByUserIds(@Param("userIds") Collection<Long> userIds);
}
