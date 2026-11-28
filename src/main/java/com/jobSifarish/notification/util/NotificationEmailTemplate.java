package com.jobSifarish.notification.util;

import java.util.Map;

public class NotificationEmailTemplate {

    public static String buildEmail(String recipientName, String title, String message, String actionUrl, Map<String, Object> metadata) {
        String safeName = (recipientName != null && !recipientName.isBlank()) ? recipientName : "Member";
        String safeTitle = (title != null && !title.isBlank()) ? title : "Notification Alert";
        String safeMessage = (message != null && !message.isBlank()) ? message : "You have a new update on JobSifarish.";

        StringBuilder metaHtml = new StringBuilder();
        if (metadata != null && !metadata.isEmpty()) {
            metaHtml.append("<div style=\"margin: 20px 0; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px 18px;\">");
            metaHtml.append("<table style=\"width: 100%; border-collapse: collapse; font-size: 14px; color: #334155;\">");
            for (Map.Entry<String, Object> entry : metadata.entrySet()) {
                if (entry.getValue() != null) {
                    metaHtml.append("<tr>")
                            .append("<td style=\"padding: 4px 8px; font-weight: 600; color: #475569; width: 35%;\">")
                            .append(escapeHtml(entry.getKey()))
                            .append(":</td>")
                            .append("<td style=\"padding: 4px 8px; color: #0f172a;\">")
                            .append(escapeHtml(String.valueOf(entry.getValue())))
                            .append("</td>")
                            .append("</tr>");
                }
            }
            metaHtml.append("</table></div>");
        }

        StringBuilder ctaHtml = new StringBuilder();
        if (actionUrl != null && !actionUrl.isBlank()) {
            ctaHtml.append("<div style=\"margin: 28px 0; text-align: center;\">")
                    .append("<a href=\"").append(actionUrl).append("\" ")
                    .append("style=\"background: #4f46e5; color: #ffffff; text-decoration: none; padding: 12px 28px; ")
                    .append("border-radius: 6px; font-weight: 600; font-size: 14px; display: inline-block; ")
                    .append("box-shadow: 0 2px 4px rgba(79, 70, 229, 0.2);\">")
                    .append("View Details on JobSifarish")
                    .append("</a></div>");
        }

        return "<!DOCTYPE html>\n" +
                "<html>\n" +
                "<head>\n" +
                "  <meta charset=\"utf-8\">\n" +
                "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "  <title>" + escapeHtml(safeTitle) + "</title>\n" +
                "</head>\n" +
                "<body style=\"margin: 0; padding: 0; background-color: #f1f5f9; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">\n" +
                "  <table role=\"presentation\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\">\n" +
                "    <tr>\n" +
                "      <td align=\"center\" style=\"padding: 40px 10px;\">\n" +
                "        <table role=\"presentation\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 600px; background-color: #ffffff; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.07);\">\n" +
                "          <!-- Header Banner -->\n" +
                "          <tr>\n" +
                "            <td style=\"background: linear-gradient(135deg, #4338ca 0%, #6366f1 100%); padding: 28px 32px; text-align: left;\">\n" +
                "              <h1 style=\"margin: 0; color: #ffffff; font-size: 22px; font-weight: 700; letter-spacing: -0.5px;\">JobSifarish</h1>\n" +
                "              <p style=\"margin: 4px 0 0 0; color: #e0e7ff; font-size: 13px;\">Professional Networking & Mentorship Platform</p>\n" +
                "            </td>\n" +
                "          </tr>\n" +
                "          <!-- Main Body -->\n" +
                "          <tr>\n" +
                "            <td style=\"padding: 32px;\">\n" +
                "              <h2 style=\"margin: 0 0 16px 0; color: #1e293b; font-size: 18px; font-weight: 600;\">" + escapeHtml(safeTitle) + "</h2>\n" +
                "              <p style=\"margin: 0 0 16px 0; color: #334155; font-size: 15px; line-height: 1.6;\">Hello " + escapeHtml(safeName) + ",</p>\n" +
                "              <p style=\"margin: 0 0 20px 0; color: #475569; font-size: 15px; line-height: 1.6;\">" + escapeHtml(safeMessage) + "</p>\n" +
                "              " + metaHtml + "\n" +
                "              " + ctaHtml + "\n" +
                "              <hr style=\"border: none; border-top: 1px solid #f1f5f9; margin: 28px 0;\">\n" +
                "              <p style=\"margin: 0; color: #94a3b8; font-size: 13px; line-height: 1.5;\">Need help? Feel free to reach out to our team or review your account activity directly on the platform.</p>\n" +
                "            </td>\n" +
                "          </tr>\n" +
                "          <!-- Footer -->\n" +
                "          <tr>\n" +
                "            <td style=\"background-color: #f8fafc; padding: 20px 32px; text-align: center; border-top: 1px solid #e2e8f0;\">\n" +
                "              <p style=\"margin: 0 0 6px 0; color: #64748b; font-size: 12px;\">&copy; 2026 JobSifarish Inc. All rights reserved.</p>\n" +
                "              <p style=\"margin: 0; color: #94a3b8; font-size: 11px;\">You received this notification according to your JobSifarish alert settings.</p>\n" +
                "            </td>\n" +
                "          </tr>\n" +
                "        </table>\n" +
                "      </td>\n" +
                "    </tr>\n" +
                "  </table>\n" +
                "</body>\n" +
                "</html>";
    }

    private static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
