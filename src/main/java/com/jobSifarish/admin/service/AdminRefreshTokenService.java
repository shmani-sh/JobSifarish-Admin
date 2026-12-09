package com.jobSifarish.admin.service;

import com.jobSifarish.admin.entity.AdminRefreshTokenDO;
import com.jobSifarish.admin.entity.AdminUserModel;

public interface AdminRefreshTokenService {

    AdminRefreshTokenDO createRefreshToken(AdminUserModel adminUser);

    AdminRefreshTokenDO verifyExpiration(AdminRefreshTokenDO token);

    AdminRefreshTokenDO findByToken(String token);

    void deleteByAdmin(AdminUserModel adminUser);

    void deleteByToken(String token);
}
