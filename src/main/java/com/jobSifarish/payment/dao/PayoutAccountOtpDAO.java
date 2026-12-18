package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.PayoutAccountOtpDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayoutAccountOtpDAO extends JpaRepository<PayoutAccountOtpDO, Long> {

    Optional<PayoutAccountOtpDO> findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(Long mentorUserId);

    List<PayoutAccountOtpDO> findByMentorUserIdAndStatus(Long mentorUserId, String status);

    /** Codes sent to the mentor since a moment, oldest first (for the send limit and cooldown). */
    List<PayoutAccountOtpDO> findByMentorUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(Long mentorUserId, Long since);
}
