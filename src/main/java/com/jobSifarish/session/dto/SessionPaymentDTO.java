package com.jobSifarish.session.dto;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionPaymentDTO {

    private Long paymentId;
    private String orderId;
    private String transactionId;
    private Double amount;
    private String currency;
    private String status;
    private String payoutStatus;
    private Long paidAt;

    public static SessionPaymentDTO fromSession(LiveSessionDO session) {
        if (session == null) {
            return null;
        }

        PaymentDO payment = session.getPayment();

        String status = "PENDING";
        String payoutStatus = "PENDING";
        Double amount = session.getTotalAmount();
        String orderId = session.getRazorpayOrderId();
        String transactionId = session.getRazorpayPaymentId();
        Long paidAt = null;
        Long paymentId = null;

        if (payment != null) {
            paymentId = payment.getPaymentId();
            if (payment.getOrderId() != null && !payment.getOrderId().isBlank()) {
                orderId = payment.getOrderId();
            }
            if (payment.getTransactionId() != null && !payment.getTransactionId().isBlank()) {
                transactionId = payment.getTransactionId();
            }
            if (payment.getPaymentAmount() > 0) {
                amount = payment.getPaymentAmount();
            }
            paidAt = payment.getPaymentTime();
            status = payment.getPaymentStatus() != null ? payment.getPaymentStatus() : "SUCCESS";
        } else if (session.getStatus() == SessionStatus.CONFIRMED || session.getStatus() == SessionStatus.COMPLETED) {
            status = "SUCCESS";
            paidAt = session.getUpdatedAt() != null ? session.getUpdatedAt() : session.getCreatedAt();
        }

        if (session.getStatus() == SessionStatus.COMPLETED) {
            payoutStatus = "COMPLETED";
        } else if (session.getStatus() == SessionStatus.CONFIRMED || session.getStatus() == SessionStatus.RESCHEDULE_REQUESTED) {
            payoutStatus = "IN_PROCESS";
        } else if (session.getStatus() == SessionStatus.ACCEPTED) {
            payoutStatus = "PENDING";
            status = "PENDING";
        } else if (session.getStatus() == SessionStatus.CANCELLED || session.getStatus() == SessionStatus.REJECTED) {
            payoutStatus = "CANCELLED";
            if (session.getRazorpayPaymentId() != null && !session.getRazorpayPaymentId().isBlank()) {
                status = "REFUNDED";
            }
        }

        return SessionPaymentDTO.builder()
                .paymentId(paymentId)
                .orderId(orderId)
                .transactionId(transactionId)
                .amount(amount)
                .currency(session.getCurrency() != null ? session.getCurrency() : "INR")
                .status(status)
                .payoutStatus(payoutStatus)
                .paidAt(paidAt)
                .build();
    }
}
