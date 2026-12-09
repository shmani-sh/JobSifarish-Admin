package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.dao.AdminRefreshTokenDAO;
import com.jobSifarish.admin.entity.AdminRefreshTokenDO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.service.AdminRefreshTokenService;
import com.jobSifarish.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminRefreshTokenServiceImpl implements AdminRefreshTokenService {

    private final AdminRefreshTokenDAO adminRefreshTokenDAO;

    private static final long REFRESH_TOKEN_VALIDITY_DAYS = 7L;

    @Override
    @Transactional
    public AdminRefreshTokenDO createRefreshToken(AdminUserModel adminUser) {
        AdminRefreshTokenDO refreshToken = adminRefreshTokenDAO.findByAdminUser(adminUser)
                .orElseGet(() -> AdminRefreshTokenDO.builder().adminUser(adminUser).build());

        refreshToken.setToken(UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""));
        refreshToken.setExpiryDate(Instant.now().plus(REFRESH_TOKEN_VALIDITY_DAYS, ChronoUnit.DAYS));

        return adminRefreshTokenDAO.save(refreshToken);
    }

    @Override
    public AdminRefreshTokenDO verifyExpiration(AdminRefreshTokenDO token) {
        if (token.isExpired()) {
            adminRefreshTokenDAO.delete(token);
            throw new UnauthorizedException("Refresh token has expired. Please log in again.");
        }
        return token;
    }

    @Override
    public AdminRefreshTokenDO findByToken(String token) {
        return adminRefreshTokenDAO.findByToken(token)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token."));
    }

    @Override
    @Transactional
    public void deleteByAdmin(AdminUserModel adminUser) {
        adminRefreshTokenDAO.deleteByAdminUser(adminUser);
    }

    @Override
    @Transactional
    public void deleteByToken(String token) {
        adminRefreshTokenDAO.deleteByToken(token);
    }
}
