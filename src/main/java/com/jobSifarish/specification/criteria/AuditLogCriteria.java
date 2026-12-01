package com.jobSifarish.specification.criteria;

/** Filters for the admin audit log. Every field is optional. */
public record AuditLogCriteria(String targetType, String targetId, String adminEmail, String action) {

    public AuditLogCriteria {
        targetType = CriteriaValues.code(targetType);
        targetId = CriteriaValues.text(targetId);
        adminEmail = CriteriaValues.lower(adminEmail);
        action = CriteriaValues.code(action);
    }
}
