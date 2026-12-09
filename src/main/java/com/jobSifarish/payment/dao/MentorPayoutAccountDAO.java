package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MentorPayoutAccountDAO extends JpaRepository<MentorPayoutAccountDO, Long> {

    List<MentorPayoutAccountDO> findByUserOrderByCreatedAtDesc(UserDO user);

    List<MentorPayoutAccountDO> findByUserOrderByUpdatedAtDesc(UserDO user);

    Optional<MentorPayoutAccountDO> findFirstByUserAndIsPrimaryTrueOrderByCreatedAtDesc(UserDO user);

    Optional<MentorPayoutAccountDO> findFirstByUserAndIsPrimaryTrueOrderByUpdatedAtDesc(UserDO user);

    Optional<MentorPayoutAccountDO> findFirstByUser_UserIdAndIsPrimaryTrueOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<MentorPayoutAccountDO> findByVerificationStatus(String verificationStatus);

    @EntityGraph(attributePaths = {"user"})
    List<MentorPayoutAccountDO> findByVerificationStatusAndIsPrimaryTrue(String verificationStatus);

    boolean existsByUserAndVerificationStatusAndIdNot(UserDO user, String verificationStatus, Long id);

    @Override
    @EntityGraph(attributePaths = {"user"})
    Optional<MentorPayoutAccountDO> findById(Long id);
}
