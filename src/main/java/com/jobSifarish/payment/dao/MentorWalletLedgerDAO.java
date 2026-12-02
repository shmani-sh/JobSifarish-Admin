package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.MentorWalletLedgerDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MentorWalletLedgerDAO extends JpaRepository<MentorWalletLedgerDO, Long> {

    Page<MentorWalletLedgerDO> findByMentorOrderByCreatedAtDesc(UserDO mentor, Pageable pageable);

    List<MentorWalletLedgerDO> findByMentorAndSettledFalseOrderByCreatedAtAsc(UserDO mentor);
}
