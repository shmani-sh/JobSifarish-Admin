package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.CancellationStrikeLogDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CancellationStrikeLogDAO extends JpaRepository<CancellationStrikeLogDO, Long> {

    Page<CancellationStrikeLogDO> findByUserOrderByCreatedAtDesc(UserDO user, Pageable pageable);

    long countByUser(UserDO user);

    @Query("select coalesce(sum(c.strikeWeight), 0) from CancellationStrikeLogDO c " +
            "where c.user = :user and c.createdAt >= :since")
    int sumStrikeWeightSince(@Param("user") UserDO user, @Param("since") Long since);
}
