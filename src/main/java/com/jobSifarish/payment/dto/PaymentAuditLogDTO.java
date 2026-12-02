package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentAuditLogDTO {

    private Long id;
    private Long paymentId;
    private Long sessionId;
    private String orderId;
    private Long actorUserId;
    private String actorRole;
    private String eventType;
    private String previousStatus;
    private String newStatus;
    private Double amount;
    private String details;
    private Long createdAt;

    public static PaymentAuditLogDTO from(PaymentAuditLogDO row) {
        return PaymentAuditLogDTO.builder()
                .id(row.getId())
                .paymentId(row.getPaymentId())
                .sessionId(row.getSessionId())
                .orderId(row.getOrderId())
                .actorUserId(row.getActorUserId())
                .actorRole(row.getActorRole())
                .eventType(row.getEventType())
                .previousStatus(row.getPreviousStatus())
                .newStatus(row.getNewStatus())
                .amount(row.getAmount())
                .details(row.getDetails())
                .createdAt(row.getCreatedAt())
                .build();
    }
}
