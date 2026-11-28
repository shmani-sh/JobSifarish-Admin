package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.ReportDiscussionDO;
import com.jobSifarish.user.entity.ReportUserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportDiscussionDAO extends JpaRepository<ReportDiscussionDO, Long> {

    @Query("from ReportDiscussionDO rd where rd.reportUserDO = :reportUserDO order by rd.sentTime asc")
    List<ReportDiscussionDO> findByReportUserDOOrderBySentTimeAsc(ReportUserDO reportUserDO);

    @Query("from ReportDiscussionDO rd where rd.reportUserDO = :reportUserDO order by rd.sentTime asc")
    Page<ReportDiscussionDO> findByReportUserDO(ReportUserDO reportUserDO, Pageable pageable);
}
