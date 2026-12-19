package com.jobSifarish.notification.util;

import java.util.Map;

import com.jobSifarish.shared.mail.EmailLayout;

/** The general notification e-mail, in the shared JobSifarish design ({@link EmailLayout}). */
public class NotificationEmailTemplate {

    public static String buildEmail(String recipientName, String title, String message, String actionUrl, Map<String, Object> metadata) {
        String safeTitle = (title != null && !title.isBlank()) ? title : "New notification";
        String safeMessage = (message != null && !message.isBlank()) ? message : "You have a new update on JobSifarish.";
        String body = EmailLayout.greeting(recipientName)
                + EmailLayout.p(EmailLayout.esc(safeMessage))
                + EmailLayout.details(metadata)
                + EmailLayout.button(actionUrl, "View on JobSifarish");
        return EmailLayout.page(safeTitle, body, "You received this e-mail according to your JobSifarish alert settings.");
    }

    /** Puts a ready-made body (user data already escaped) in the shared design. */
    public static String wrap(String title, String bodyHtml, String footerNote) {
        return EmailLayout.page(title, bodyHtml, footerNote);
    }
}
