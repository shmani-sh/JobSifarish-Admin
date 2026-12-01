package com.jobSifarish.session.dao;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.session.dao.projection.CountAndAmount;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LiveSessionDAO extends JpaRepository<LiveSessionDO, Long>, JpaSpecificationExecutor<LiveSessionDO> {

    /** Session list loads mentor, learner and payment in the same query (no N+1 per row). */
    @Override
    @EntityGraph(attributePaths = {"provider", "learner", "payment"})
    Page<LiveSessionDO> findAll(Specification<LiveSessionDO> spec, Pageable pageable);

    long countByStatus(SessionStatus status);

    long countByProvider(UserDO provider);

    long countByLearner(UserDO learner);

    Optional<LiveSessionDO> findByPayment(PaymentDO payment);

    List<LiveSessionDO> findByPaymentIn(Collection<PaymentDO> payments);

    /** Upcoming sessions where the user is mentor or learner, in one of the given (open) statuses. */
    @EntityGraph(attributePaths = {"provider", "learner", "payment"})
    @Query("select s from LiveSessionDO s where (s.provider = :user or s.learner = :user) " +
            "and s.status in :statuses and s.scheduledEndTime > :now")
    List<LiveSessionDO> findUpcomingForUser(@Param("user") UserDO user,
                                            @Param("statuses") Collection<SessionStatus> statuses,
                                            @Param("now") Long now);

    /** Same as above but only where the user is the mentor. */
    @EntityGraph(attributePaths = {"provider", "learner", "payment"})
    @Query("select s from LiveSessionDO s where s.provider = :user and s.status in :statuses and s.scheduledEndTime > :now")
    List<LiveSessionDO> findUpcomingHostedBy(@Param("user") UserDO user,
                                             @Param("statuses") Collection<SessionStatus> statuses,
                                             @Param("now") Long now);

    /** Number and total amount of bookings not paid yet (always one row). */
    @Query("select count(s) as total, coalesce(sum(s.totalAmount), 0) as amount from LiveSessionDO s " +
            "where s.status in :statuses and s.payment is null")
    CountAndAmount sumAwaitingPayment(@Param("statuses") Collection<SessionStatus> statuses);
}
