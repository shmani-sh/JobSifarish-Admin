package com.jobSifarish.payment.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** How many payments and their total in rupees. */
@Schema(description = "Number of payments and their total in INR")
public record AmountCount(long count, double amount) {

    public static final AmountCount ZERO = new AmountCount(0, 0.0);
}
