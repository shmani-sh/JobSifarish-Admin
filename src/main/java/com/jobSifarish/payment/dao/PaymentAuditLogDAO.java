package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentAuditLogDAO extends JpaRepository<PaymentAuditLogDO, Long> {

    List<PaymentAuditLogDO> findByPaymentIdOrderByCreatedAtAsc(Long paymentId);

    List<PaymentAuditLogDO> findByOrderIdOrderByCreatedAtAsc(String orderId);
}
