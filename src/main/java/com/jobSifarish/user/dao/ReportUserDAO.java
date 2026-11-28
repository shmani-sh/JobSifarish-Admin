package com.jobSifarish.user.dao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;

@Repository
public interface ReportUserDAO extends JpaRepository<ReportUserDO, Long>, JpaSpecificationExecutor<ReportUserDO> {
    long countByStatus(String status);


	@Query("from ReportUserDO urd where urd.reportedByUserDO in (:userDO) and urd.reportedToUserDO in (:reportedToUserDO)")
	public ReportUserDO findIsUserReported(UserDO userDO, UserDO reportedToUserDO);

	@Query("from ReportUserDO urd where urd.reportedByUserDO in (:userDO) and urd.reportedToUserDO in (:reportedToUserDO) and urd.status = 'ACTIVE'")
	public ReportUserDO findActiveReport(UserDO userDO, UserDO reportedToUserDO);

	@Query("from ReportUserDO urd where urd.reportedByUserDO in (:userDO) and urd.reportedToUserDO in (:reportedToUserDO) order by urd.reportTime desc")
	public List<ReportUserDO> findReportsBetweenUsers(UserDO userDO, UserDO reportedToUserDO);

	@Query("from ReportUserDO urd where urd.reportedToUserDO in (:reportedToUserDO)")
	public List<ReportUserDO> getUserReportedList(UserDO reportedToUserDO);

	@Query("from ReportUserDO urd where urd.reportedToUserDO in (:reportedToUserDO) order by urd.reportTime desc")
	public Page<ReportUserDO> getUserReportedList(UserDO reportedToUserDO, Pageable pageRequest);

	@Query("from ReportUserDO urd where urd.reportedByUserDO in (:reportedByUserDO) order by urd.reportTime desc")
	public Page<ReportUserDO> getReportsFiledByUser(UserDO reportedByUserDO, Pageable pageRequest);

}
