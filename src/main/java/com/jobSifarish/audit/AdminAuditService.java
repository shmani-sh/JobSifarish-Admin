package com.jobSifarish.audit;

import com.jobSifarish.specification.criteria.AuditLogCriteria;
import org.springframework.data.domain.Page;

import java.util.LinkedHashMap;
import java.util.Map;

public interface AdminAuditService {

    void record(String action, AuditTarget targetType, Object targetId,
                Object before, Object after, String remarks);

    void recordSystem(String action, AuditTarget targetType, Object targetId,
                      Object before, Object after, String remarks);

    Page<AuditLogItemDTO> search(AuditLogCriteria criteria, int pageNo, int noOfRecords);

    /** Convenience to build small before/after snapshots. */
    static Map<String, Object> snapshot(Object... keyValues) {
        LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }
}
