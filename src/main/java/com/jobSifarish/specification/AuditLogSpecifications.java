package com.jobSifarish.specification;

import com.jobSifarish.audit.AdminAuditLogDO;
import com.jobSifarish.specification.criteria.AuditLogCriteria;
import org.springframework.data.jpa.domain.Specification;

/** Query building for {@link AdminAuditLogDO}. */
public final class AuditLogSpecifications {

    private AuditLogSpecifications() {
    }

    public static Specification<AdminAuditLogDO> matching(AuditLogCriteria c) {
        return Specification.allOf(
                targetType(c.targetType()),
                targetId(c.targetId()),
                adminEmail(c.adminEmail()),
                action(c.action()));
    }

    public static Specification<AdminAuditLogDO> targetType(String targetType) {
        return targetType == null ? null : (root, q, cb) -> cb.equal(root.get("targetType"), targetType);
    }

    public static Specification<AdminAuditLogDO> targetId(String targetId) {
        return targetId == null ? null : (root, q, cb) -> cb.equal(root.get("targetId"), targetId);
    }

    public static Specification<AdminAuditLogDO> adminEmail(String lowerCaseEmail) {
        return lowerCaseEmail == null ? null : (root, q, cb) -> cb.equal(cb.lower(root.get("adminEmail")), lowerCaseEmail);
    }

    public static Specification<AdminAuditLogDO> action(String action) {
        return action == null ? null : (root, q, cb) -> cb.equal(root.get("action"), action);
    }
}
