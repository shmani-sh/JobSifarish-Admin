package com.jobSifarish.user.dao;

import com.jobSifarish.dao.projection.IdCount;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ReportUserDAO extends JpaRepository<ReportUserDO, Long>, JpaSpecificationExecutor<ReportUserDO> {

    @Override
    @EntityGraph(attributePaths = {"reportedByUserDO", "reportedToUserDO"})
    Page<ReportUserDO> findAll(Specification<ReportUserDO> spec, Pageable pageable);

    long countByStatus(String status);

    long countByReportedToUserDO(UserDO reportedToUserDO);

    @Query("from ReportUserDO urd where urd.reportedToUserDO = :reportedToUserDO order by urd.reportTime desc")
    List<ReportUserDO> getUserReportedList(@Param("reportedToUserDO") UserDO reportedToUserDO);

    /** Report counts for a page of users in one query. Columns: userId, count. */
    @Query("select r.reportedToUserDO.userId as entityId, count(r) as total from ReportUserDO r where r.reportedToUserDO.userId in :userIds group by r.reportedToUserDO.userId")
    List<IdCount> countByReportedUserIds(@Param("userIds") Collection<Long> userIds);

    @Query("select count(r) > 0 from ReportUserDO r where r.reportedToUserDO = :user and upper(r.status) in :statuses")
    boolean existsOpenReportAgainst(@Param("user") UserDO user, @Param("statuses") Collection<String> statuses);

}
