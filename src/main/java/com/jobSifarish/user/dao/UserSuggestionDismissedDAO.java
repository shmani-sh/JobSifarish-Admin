package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.UserSuggestionDismissedDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSuggestionDismissedDAO extends JpaRepository<UserSuggestionDismissedDO, Long> {

    @Query("SELECT d.dismissedUserId FROM UserSuggestionDismissedDO d WHERE d.userId = :userId")
    List<Long> findDismissedUserIdsByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndDismissedUserId(Long userId, Long dismissedUserId);

    Optional<UserSuggestionDismissedDO> findByUserIdAndDismissedUserId(Long userId, Long dismissedUserId);
}
