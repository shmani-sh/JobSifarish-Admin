package com.jobSifarish.session.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionPaymentOrderDTO {

    private String sessionId;
    private String razorpayOrderId;
    private Double amount;
    private String currency;
    private String razorpayKeyId;
}
