package com.jobSifarish.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface AdminAuditLogDAO extends JpaRepository<AdminAuditLogDO, Long>, JpaSpecificationExecutor<AdminAuditLogDO> {
}
