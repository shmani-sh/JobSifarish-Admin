package com.jobSifarish.user.service;

import com.jobSifarish.user.entity.RefreshTokenDO;
import com.jobSifarish.user.entity.UserDO;

public interface RefreshTokenService {

    RefreshTokenDO createRefreshToken(UserDO user);

    RefreshTokenDO verifyExpiration(RefreshTokenDO token);

    RefreshTokenDO findByToken(String token);

    void deleteByUser(UserDO user);

    void deleteByToken(String token);
}
