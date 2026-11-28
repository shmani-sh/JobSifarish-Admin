package com.jobSifarish.user.service.impl;

import com.jobSifarish.exception.UnauthorizedException;
import com.jobSifarish.user.dao.RefreshTokenDAO;
import com.jobSifarish.user.entity.RefreshTokenDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenDAO refreshTokenDAO;

    // 7 Days Refresh Token Validity
    private static final long REFRESH_TOKEN_VALIDITY_DAYS = 7L;

    @Override
    @Transactional
    public RefreshTokenDO createRefreshToken(UserDO user) {
        RefreshTokenDO refreshToken = refreshTokenDAO.findByUser(user)
                .orElseGet(() -> RefreshTokenDO.builder().user(user).build());

        refreshToken.setToken(UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""));
        refreshToken.setExpiryDate(Instant.now().plus(REFRESH_TOKEN_VALIDITY_DAYS, ChronoUnit.DAYS));

        return refreshTokenDAO.save(refreshToken);
    }

    @Override
    public RefreshTokenDO verifyExpiration(RefreshTokenDO token) {
        if (token.isExpired()) {
            refreshTokenDAO.delete(token);
            throw new UnauthorizedException("Refresh token has expired. Please log in again.");
        }
        return token;
    }

    @Override
    public RefreshTokenDO findByToken(String token) {
        return refreshTokenDAO.findByToken(token)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token."));
    }

    @Override
    @Transactional
    public void deleteByUser(UserDO user) {
        refreshTokenDAO.deleteByUser(user);
    }

    @Override
    @Transactional
    public void deleteByToken(String token) {
        refreshTokenDAO.deleteByToken(token);
    }
}
