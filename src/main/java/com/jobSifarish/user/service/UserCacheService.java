package com.jobSifarish.user.service;

import com.jobSifarish.user.dto.UserBaseProfileDTO;

public interface UserCacheService {

    /**
     * Retrieves static/public user profile details cached in Redis.
     * Caches under cache name 'users' with the raw user ID as the key.
     */
    UserBaseProfileDTO getCachedUserBase(Long rawUserId);

    /**
     * Evicts the cached user profile entry from Redis whenever any field,
     * skill, education, experience, achievement, or media is modified.
     */
    void evictUserCache(Long rawUserId);
}
