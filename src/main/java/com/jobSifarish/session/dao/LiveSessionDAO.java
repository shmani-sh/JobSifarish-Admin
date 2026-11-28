package com.jobSifarish.session.dao;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LiveSessionDAO extends JpaRepository<LiveSessionDO, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<LiveSessionDO> {
    long countByStatus(com.jobSifarish.session.enums.SessionStatus status);


    @Query("SELECT s FROM LiveSessionDO s WHERE s.learner = :learner " +
           "AND (:status IS NULL OR s.status = :status) ORDER BY s.scheduledStartTime DESC")
    Page<LiveSessionDO> findByLearnerAndStatus(
            @Param("learner") UserDO learner,
            @Param("status") SessionStatus status,
            Pageable pageable);

    @Query("SELECT s FROM LiveSessionDO s WHERE s.provider = :provider " +
           "AND (:status IS NULL OR s.status = :status) ORDER BY s.scheduledStartTime DESC")
    Page<LiveSessionDO> findByProviderAndStatus(
            @Param("provider") UserDO provider,
            @Param("status") SessionStatus status,
            Pageable pageable);

    Optional<LiveSessionDO> findByRazorpayOrderId(String razorpayOrderId);

    Optional<LiveSessionDO> findByRazorpayPaymentId(String razorpayPaymentId);

    Optional<LiveSessionDO> findByPayment(PaymentDO payment);

    List<LiveSessionDO> findByProvider(UserDO provider);

    List<LiveSessionDO> findByLearner(UserDO learner);

    @Query("SELECT COUNT(s) > 0 FROM LiveSessionDO s WHERE s.learner = :learner AND s.provider = :provider AND s.status = :status")
    boolean existsByLearnerAndProviderAndStatus(
            @Param("learner") UserDO learner,
            @Param("provider") UserDO provider,
            @Param("status") SessionStatus status);

    @Query("SELECT s FROM LiveSessionDO s WHERE s.learner = :learner AND s.provider = :provider AND s.status = :status AND s.ratingValue IS NULL ORDER BY s.scheduledStartTime DESC")
    List<LiveSessionDO> findUnreviewedCompletedSessions(
            @Param("learner") UserDO learner,
            @Param("provider") UserDO provider,
            @Param("status") SessionStatus status);

    @Query("SELECT COUNT(s) FROM LiveSessionDO s WHERE s.provider = :provider AND s.status = :status")
    long countByProviderAndStatus(@Param("provider") UserDO provider, @Param("status") SessionStatus status);

    @Query("SELECT s.provider.userId, COUNT(s) FROM LiveSessionDO s WHERE s.provider.userId IN :userIds AND s.status = com.jobSifarish.session.enums.SessionStatus.COMPLETED GROUP BY s.provider.userId")
    List<Object[]> countCompletedSessionsByProviderUserIds(@Param("userIds") List<Long> userIds);
}
