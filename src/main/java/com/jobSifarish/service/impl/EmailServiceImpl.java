package com.jobSifarish.service.impl;

import com.jobSifarish.service.EmailService;
import com.jobSifarish.shared.mail.Mailbody;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    @Autowired
    private JavaMailSender emailSender;

    @Value("${mail_reply_email}")
    private String replyFromMail;

    @Async("mailTaskExecutor")
    @Override
    public CompletableFuture<Void> sendOtpEmail(String recipientEmail, String recipientName, int otp) {
        try {
            String otpMail = Mailbody.generateOtpMail(recipientName, otp);

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(replyFromMail);
            helper.setTo(recipientEmail);
            helper.setSubject("Email Verification - JobSifarish");
            helper.setText(otpMail, true);

            emailSender.send(message);
            logger.info("OTP verification email sent successfully to {}", recipientEmail);
        } catch (Exception e) {
            logger.error("Failed to send OTP verification email to {}", recipientEmail, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("mailTaskExecutor")
    @Override
    public CompletableFuture<Void> sendForgotPasswordOtpEmail(String recipientEmail, String recipientName, int otp) {
        try {
            String mailBody = Mailbody.forgotPasswordMailBody(recipientName, otp);

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(replyFromMail);
            helper.setTo(recipientEmail);
            helper.setSubject("Password Reset Request - JobSifarish");
            helper.setText(mailBody, true);

            emailSender.send(message);
            logger.info("Forgot password OTP email sent successfully to {}", recipientEmail);
        } catch (Exception e) {
            logger.error("Failed to send forgot password OTP email to {}", recipientEmail, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("mailTaskExecutor")
    @Override
    public CompletableFuture<Void> sendChangePasswordOtpEmail(String recipientEmail, String recipientName, int otp) {
        try {
            String mailBody = Mailbody.changePasswordMailBody(recipientName, otp);

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(replyFromMail);
            helper.setTo(recipientEmail);
            helper.setSubject("Change Password Request - JobSifarish");
            helper.setText(mailBody, true);

            emailSender.send(message);
            logger.info("Change password OTP email sent successfully to {}", recipientEmail);
        } catch (Exception e) {
            logger.error("Failed to send change password OTP email to {}", recipientEmail, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("mailTaskExecutor")
    @Override
    public CompletableFuture<Void> sendPasswordChangedConfirmationEmail(String recipientEmail, String recipientName) {
        try {
            String mailBody = Mailbody.passwordChangeMailBody(recipientName);

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(replyFromMail);
            helper.setTo(recipientEmail);
            helper.setSubject("Password Changed Successfully - JobSifarish");
            helper.setText(mailBody, true);

            emailSender.send(message);
            logger.info("Password change confirmation email sent successfully to {}", recipientEmail);
        } catch (Exception e) {
            logger.error("Failed to send password change confirmation email to {}", recipientEmail, e);
        }
        return CompletableFuture.completedFuture(null);
    }
}
