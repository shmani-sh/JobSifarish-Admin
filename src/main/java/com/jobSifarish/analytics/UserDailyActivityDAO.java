package com.jobSifarish.analytics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface UserDailyActivityDAO extends JpaRepository<UserDailyActivityDO, Long> {

    /** userId, activityDate, activeMinutes of every row in the range. */
    @Query("select a.userId, a.activityDate, a.activeMinutes from UserDailyActivityDO a "
            + "where a.activityDate between :from and :to")
    List<Object[]> rows(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Per user: userId, minutes, days active, last seen, first seen. */
    @Query("select a.userId, sum(a.activeMinutes), count(a), max(a.lastSeenAt), min(a.firstSeenAt) from UserDailyActivityDO a "
            + "where a.activityDate between :from and :to group by a.userId")
    List<Object[]> perUser(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select a.userId, sum(a.activeMinutes) from UserDailyActivityDO a "
            + "where a.activityDate between :from and :to and a.userId in :ids group by a.userId")
    List<Object[]> minutesOf(@Param("ids") Collection<Long> ids, @Param("from") LocalDate from, @Param("to") LocalDate to);

    List<UserDailyActivityDO> findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(Long userId, LocalDate from, LocalDate to);

    @Query("select min(a.activityDate) from UserDailyActivityDO a")
    LocalDate firstDay();

    @Query("select min(a.activityDate) from UserDailyActivityDO a where a.userId = :userId")
    LocalDate firstDayOf(@Param("userId") Long userId);
}
