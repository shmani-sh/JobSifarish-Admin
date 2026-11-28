package com.jobSifarish.service;

import java.util.concurrent.CompletableFuture;

public interface EmailService {

    CompletableFuture<Void> sendOtpEmail(String recipientEmail, String recipientName, int otp);

    CompletableFuture<Void> sendForgotPasswordOtpEmail(String recipientEmail, String recipientName, int otp);

    CompletableFuture<Void> sendChangePasswordOtpEmail(String recipientEmail, String recipientName, int otp);

    CompletableFuture<Void> sendPasswordChangedConfirmationEmail(String recipientEmail, String recipientName);
}
