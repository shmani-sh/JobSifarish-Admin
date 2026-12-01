package com.jobSifarish.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.ratelimit.IpRateLimiterService;
import com.jobSifarish.specification.AuditLogSpecifications;
import com.jobSifarish.specification.criteria.AuditLogCriteria;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.Paging;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

/**
 * Writes the admin audit trail. {@link #record} joins the caller's transaction, so the audit row and the
 * business change commit or roll back together: there is never a change without its audit entry.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminAuditLogDAO auditLogDAO;
    private final CurrentAdmin currentAdmin;
    private final IpRateLimiterService ipResolver;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, AuditTarget targetType, Object targetId,
                       Object before, Object after, String remarks) {
        UserDO admin = currentAdmin.get();
        recordAs(admin.getUserId(), admin.getEmailAddress(), admin.getUserRole().name(),
                action, targetType, targetId, before, after, remarks);
    }

    /** For actions performed by the system itself (scheduled refund reconciliation). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSystem(String action, AuditTarget targetType, Object targetId,
                             Object before, Object after, String remarks) {
        recordAs(null, "SYSTEM", "SYSTEM", action, targetType, targetId, before, after, remarks);
    }

    private void recordAs(Long adminId, String adminEmail, String role, String action, AuditTarget targetType,
                          Object targetId, Object before, Object after, String remarks) {
        AdminAuditLogDO entry = AdminAuditLogDO.builder()
                .adminUserId(adminId)
                .adminEmail(adminEmail)
                .adminRole(role)
                .action(action)
                .targetType(targetType.name())
                .targetId(targetId == null ? null : String.valueOf(targetId))
                .beforeState(toJson(before))
                .afterState(toJson(after))
                .remarks(truncate(remarks, 2000))
                .ipAddress(currentIp())
                .createdAt(System.currentTimeMillis())
                .build();
        auditLogDAO.save(entry);
        log.info("AUDIT {} {} {}#{} by {}", action, remarks == null ? "" : "(" + truncate(remarks, 120) + ")",
                targetType, targetId, adminEmail);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogItemDTO> search(AuditLogCriteria criteria, int pageNo, int noOfRecords) {
        return auditLogDAO.findAll(AuditLogSpecifications.matching(criteria),
                        Paging.of(pageNo, noOfRecords, 20, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(AuditLogItemDTO::from);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    private String currentIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            return ipResolver.extractClientIp(request);
        }
        return null;
    }


    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    /** Convenience to build small before/after snapshots. */
    public static Map<String, Object> snapshot(Object... keyValues) {
        java.util.LinkedHashMap<String, Object> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }
}
