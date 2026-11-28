package com.jobSifarish.user.dao;

import com.jobSifarish.user.entity.RefreshTokenDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RefreshTokenDAO extends JpaRepository<RefreshTokenDO, Long> {

    Optional<RefreshTokenDO> findByToken(String token);

    Optional<RefreshTokenDO> findByUser(UserDO user);

    @Modifying
    void deleteByUser(UserDO user);

    @Modifying
    void deleteByToken(String token);
}
