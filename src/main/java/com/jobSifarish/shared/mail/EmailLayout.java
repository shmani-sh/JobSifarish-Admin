package com.jobSifarish.shared.mail;

import java.util.Map;

import org.springframework.web.util.HtmlUtils;

/**
 * The one JobSifarish e-mail design: an light apricot header with the title, a white card, and a grey footer with
 * "Best regards, The Jobsifarish Team". Colours come from the logo. Every e-mail is built from these pieces,
 * so all of them look the same.
 *
 * <p>Pieces that take {@code html} insert it as is: escape user data with {@link #esc} first.
 */
public final class EmailLayout {

    public static final String ORANGE = "#F5A30A";
    public static final String DARK = "#2B2B2B";
    /** Header background: a light apricot, softer on the eyes than the full brand orange. */
    public static final String HEADER = "#FDE7B8";
    /** A darker orange for the line between header and body, and for the name in the header. */
    public static final String ORANGE_DARK = "#D98E04";
    private static final String HEADER_TEXT = "#8A5A00";
    public static final String WEBSITE = "https://jobsifarish.com";
    public static final String SUPPORT_EMAIL = "support@jobsifarish.com";

    private static final String TEXT = "#333333";
    private static final String MUTED = "#777777";
    private static final String SOFT = "#FFF6E0";
    private static final String FONT = "Arial, Helvetica, sans-serif";

    private EmailLayout() {
    }

    /** The whole e-mail. {@code footerNote} (plain text) is optional. */
    public static String page(String title, String bodyHtml, String footerNote) {
        String safeTitle = title == null || title.isBlank() ? "JobSifarish" : title;
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">"
                + "<title>" + esc(safeTitle) + "</title></head>"
                + "<body style=\"margin:0;padding:0;background-color:#f4f4f4;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"background-color:#f4f4f4;\">"
                + "<tr><td align=\"center\" style=\"padding:24px 12px;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" "
                + "style=\"max-width:600px;background-color:#ffffff;border-radius:10px;overflow:hidden;"
                + "border:1px solid #e6e6e6;box-shadow:0 2px 8px rgba(0,0,0,0.06);\">"
                // Header
                + "<tr><td align=\"center\" style=\"background-color:" + HEADER + ";border-bottom:3px solid " + ORANGE_DARK + ";padding:22px 28px;font-family:" + FONT + ";\">"
                + "<div style=\"font-size:14px;font-weight:800;letter-spacing:1px;color:" + HEADER_TEXT + ";\">Jobsifarish</div>"
                + "<div style=\"margin-top:6px;font-size:22px;line-height:1.3;font-weight:700;color:" + DARK + ";\">"
                + esc(safeTitle) + "</div></td></tr>"
                // Body
                + "<tr><td style=\"padding:28px 28px 12px 28px;font-family:" + FONT + ";font-size:15px;line-height:1.6;color:" + TEXT + ";\">"
                + bodyHtml
                + "</td></tr>"
                // Footer
                + "<tr><td align=\"center\" style=\"background-color:#eeeeee;padding:18px 28px;font-family:" + FONT
                + ";font-size:12px;line-height:1.6;color:#555555;\">"
                + "Best regards,<br><b style=\"color:" + DARK + ";\">The Jobsifarish Team</b><br>"
                + "<a href=\"" + WEBSITE + "\" target=\"_blank\" style=\"color:" + DARK + ";font-weight:bold;text-decoration:underline;\">Visit our website</a>"
                + " &nbsp;&middot;&nbsp; "
                + "<a href=\"mailto:" + SUPPORT_EMAIL + "\" style=\"color:" + DARK + ";text-decoration:underline;\">" + SUPPORT_EMAIL + "</a>"
                + "<div style=\"margin-top:10px;font-size:11px;color:#888888;\">"
                + (footerNote != null && !footerNote.isBlank() ? esc(footerNote) + "<br>" : "")
                + "&copy; 2026 Jobsifarish. All rights reserved.</div>"
                + "</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    /** "Dear Name," */
    public static String greeting(String name) {
        return p("Dear " + esc(name == null || name.isBlank() ? "there" : name.trim()) + ",");
    }

    /** A paragraph. */
    public static String p(String html) {
        return "<p style=\"margin:0 0 14px 0;\">" + html + "</p>";
    }

    /** A small grey line, for hints such as "valid for 10 minutes". */
    public static String note(String html) {
        return "<p style=\"margin:0 0 14px 0;font-size:13px;color:" + MUTED + ";\">" + html + "</p>";
    }

    /** A one-time code in a large, easy-to-copy box. */
    public static String code(String code) {
        return "<div style=\"text-align:center;margin:8px 0 20px 0;\">"
                + "<span style=\"display:inline-block;padding:12px 28px;background-color:" + SOFT + ";border:2px dashed " + ORANGE
                + ";border-radius:8px;font-family:Consolas,'Courier New',monospace;font-size:30px;font-weight:bold;"
                + "letter-spacing:8px;color:" + DARK + ";\">" + esc(code) + "</span></div>";
    }

    /** Label / value rows in a soft box (values are escaped here). */
    public static String details(Map<String, ?> rows) {
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" "
                + "style=\"margin:4px 0 18px 0;background-color:" + SOFT + ";border-left:4px solid " + ORANGE + ";border-radius:6px;\">");
        for (Map.Entry<String, ?> row : rows.entrySet()) {
            if (row.getValue() == null) {
                continue;
            }
            sb.append("<tr><td style=\"padding:8px 14px;font-family:").append(FONT).append(";font-size:14px;font-weight:bold;color:")
                    .append(DARK).append(";width:38%;vertical-align:top;\">").append(esc(row.getKey())).append("</td>")
                    .append("<td style=\"padding:8px 14px;font-family:").append(FONT).append(";font-size:14px;color:").append(TEXT)
                    .append(";\">").append(esc(String.valueOf(row.getValue()))).append("</td></tr>");
        }
        return sb.append("</table>").toString();
    }

    /** An orange button. */
    public static String button(String url, String label) {
        if (url == null || url.isBlank()) {
            return "";
        }
        return "<div style=\"text-align:center;margin:8px 0 22px 0;\">"
                + "<a href=\"" + esc(url) + "\" target=\"_blank\" style=\"display:inline-block;background-color:" + ORANGE + ";color:" + DARK
                + ";font-family:" + FONT + ";font-size:15px;font-weight:bold;text-decoration:none;padding:12px 28px;border-radius:6px;\">"
                + esc(label) + "</a></div>";
    }

    /** HTML-escapes user data; null becomes "". */
    public static String esc(String text) {
        return text == null ? "" : HtmlUtils.htmlEscape(text);
    }
}
