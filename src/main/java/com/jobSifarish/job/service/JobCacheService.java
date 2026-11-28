package com.jobSifarish.job.service;

import com.jobSifarish.job.dto.JobBaseDetailsDTO;

public interface JobCacheService {

    /**
     * Retrieves static/base job details cached in Redis.
     * Caches under cache name 'jobs' with the raw job ID as the key.
     */
    JobBaseDetailsDTO getCachedJobBase(Long rawJobId);

    /**
     * Evicts the cached job base entry from Redis when updated, deleted, or status changed.
     */
    void evictJobCache(Long rawJobId);
}
