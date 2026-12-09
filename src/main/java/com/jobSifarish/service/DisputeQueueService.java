package com.jobSifarish.service;

import com.jobSifarish.dto.DisputeCountsDTO;
import com.jobSifarish.dto.DisputeItemDTO;
import org.springframework.data.domain.Page;

public interface DisputeQueueService {

    enum Type { USER_REPORT, JOB_REPORT, SESSION_PAYMENT }

    Page<DisputeItemDTO> list(String type, String status, int pageNo, int noOfRecords);

    DisputeCountsDTO openCounts();
}
