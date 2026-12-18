package com.jobSifarish.payment.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.concurrent.CompletableFuture;

/**
 * Operational security and governance email alerts for payout account changes and stale payment disputes.
 */
@Slf4j
@Service
public class AdminEmailAlertService {

    @Autowired(required = false)
    private JavaMailSender emailSender;

    @Value("${mail_reply_email:noreply.jobsifarish@gmail.com}")
    private String replyFromMail = "noreply.jobsifarish@gmail.com";

    @Async("mailTaskExecutor")
    public CompletableFuture<Void> sendDisputeEscalationAlertEmail(
            String adminEmail, String adminName, Long paymentId, long openDays) {
        if (emailSender == null || adminEmail == null || adminEmail.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            String name = HtmlUtils.htmlEscape(adminName != null ? adminName : "Admin");
            String mailBody = "<div style=\"font-family:Arial,sans-serif;font-size:15px;line-height:1.6;color:#1f2937\">"
                    + "<p>Hi " + name + ",</p>"
                    + "<p>Payment dispute <b>#" + paymentId + "</b> has been open for more than <b>" + openDays
                    + " days</b> and requires an administrator decision.</p>"
                    + "<p>Please review and resolve it from the JobSifarish Admin Dispute Queue.</p>"
                    + "<p>JobSifarish Escrow Monitor</p></div>";
            sendHtml(adminEmail, "Escalated Payment Dispute #" + paymentId + " - JobSifarish Admin", mailBody);
            log.info("Dispute escalation alert e-mail sent to admin {}", adminEmail);
        } catch (Exception e) {
            log.warn("Failed to send dispute escalation alert e-mail to {}: {}", adminEmail, e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("mailTaskExecutor")
    public CompletableFuture<Void> sendPayoutAccountChangedEmail(
            String recipientEmail, String recipientName, String maskedDestination, long coolOffHours) {
        if (emailSender == null || recipientEmail == null || recipientEmail.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            String name = HtmlUtils.htmlEscape(recipientName != null ? recipientName : "Mentor");
            String dest = HtmlUtils.htmlEscape(maskedDestination != null ? maskedDestination : "your new account");
            String mailBody = "<div style=\"font-family:Arial,sans-serif;font-size:15px;line-height:1.6;color:#1f2937\">"
                    + "<p>Hi " + name + ",</p>"
                    + "<p>Your JobSifarish payout account was changed to <b>" + dest + "</b>.</p>"
                    + "<p>For your protection, payouts to a newly verified replacement account start <b>" + coolOffHours
                    + " hours</b> after verification. If you did not request this change, reset your password and contact support immediately.</p>"
                    + "<p>JobSifarish Payouts</p></div>";
            sendHtml(recipientEmail, "Security alert: your payout account was changed - JobSifarish", mailBody);
        } catch (Exception e) {
            log.warn("Failed to send payout account change e-mail to {}: {}", recipientEmail, e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("mailTaskExecutor")
    public CompletableFuture<Void> sendPayoutAccountVerificationFailedEmail(
            String recipientEmail, String recipientName, String maskedDestination, String reason, String stillPaidTo) {
        if (emailSender == null || recipientEmail == null || recipientEmail.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            String name = HtmlUtils.htmlEscape(recipientName != null ? recipientName : "Mentor");
            String dest = HtmlUtils.htmlEscape(maskedDestination != null ? maskedDestination : "your payout account");
            String why = HtmlUtils.htmlEscape(reason != null ? reason : "Bank verification failed");
            String payouts = (stillPaidTo != null && !stillPaidTo.isBlank())
                    ? "Your payouts continue going to your verified account <b>" + HtmlUtils.htmlEscape(stillPaidTo) + "</b>."
                    : "Your payouts are on hold until a verified payout account is on file.";
            String mailBody = "<div style=\"font-family:Arial,sans-serif;font-size:15px;line-height:1.6;color:#1f2937\">"
                    + "<p>Hi " + name + ",</p>"
                    + "<p>We could not verify your payout account <b>" + dest + "</b>: " + why + "</p>"
                    + "<p>Please sign in and update your payout details with an account in your own name. " + payouts + "</p>"
                    + "<p>JobSifarish Payouts</p></div>";
            sendHtml(recipientEmail, "Action needed: update your payout account - JobSifarish", mailBody);
        } catch (Exception e) {
            log.warn("Failed to send payout verification failure e-mail to {}: {}", recipientEmail, e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    /** True when e-mail can be sent at all (a mail server is configured). */
    public boolean canSend() {
        return emailSender != null;
    }

    /**
     * Sends the payout-account confirmation code to the mentor. Not async: the staff member waiting on the phone
     * must know at once whether it went out. Throws when it could not be sent.
     */
    public void sendPayoutAccountOtpEmail(String recipientEmail, String recipientName, String maskedDestination,
                                          String code, long validMinutes) throws Exception {
        String name = HtmlUtils.htmlEscape(recipientName != null ? recipientName : "Mentor");
        String dest = HtmlUtils.htmlEscape(maskedDestination != null ? maskedDestination : "your new payout account");
        String mailBody = "<div style=\"font-family:Arial,sans-serif;font-size:15px;line-height:1.6;color:#1f2937\">"
                + "<p>Hi " + name + ",</p>"
                + "<p>Our support team is confirming the payout account <b>" + dest + "</b> that was added to your "
                + "JobSifarish account. Payouts to it can start as soon as you confirm it.</p>"
                + "<p>Your confirmation code:</p>"
                + "<p style=\"font-size:28px;font-weight:bold;letter-spacing:6px\">" + HtmlUtils.htmlEscape(code) + "</p>"
                + "<p>It is valid for <b>" + validMinutes + " minutes</b>. Share it only with the JobSifarish support "
                + "person you are speaking to, and only if <b>you</b> added this account.</p>"
                + "<p>If you did not add this account, do not share the code. Change your password and reply to this "
                + "e-mail right away.</p>"
                + "<p>JobSifarish Payouts</p></div>";
        sendHtml(recipientEmail, "Your payout account confirmation code - JobSifarish", mailBody);
    }

    private void sendHtml(String to, String subject, String html) throws Exception {
        MimeMessage message = emailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(replyFromMail);
        helper.setTo(to);
        helper.setSubject(subject);
        helper.setText(html, true);
        emailSender.send(message);
    }
}
