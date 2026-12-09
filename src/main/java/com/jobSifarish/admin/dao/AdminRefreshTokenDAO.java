package com.jobSifarish.admin.dao;

import com.jobSifarish.admin.entity.AdminRefreshTokenDO;
import com.jobSifarish.admin.entity.AdminUserModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AdminRefreshTokenDAO extends JpaRepository<AdminRefreshTokenDO, Long> {

    Optional<AdminRefreshTokenDO> findByToken(String token);

    Optional<AdminRefreshTokenDO> findByAdminUser(AdminUserModel adminUser);

    @Modifying
    void deleteByAdminUser(AdminUserModel adminUser);

    @Modifying
    void deleteByToken(String token);
}
