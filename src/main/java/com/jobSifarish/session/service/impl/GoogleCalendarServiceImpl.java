package com.jobSifarish.session.service.impl;

import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.service.GoogleCalendarService;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
public class GoogleCalendarServiceImpl implements GoogleCalendarService {

    private static final DateTimeFormatter ICS_DATE_FORMAT = DateTimeFormatter
            .ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);

    private static final String MEET_CHARS = "abcdefghijklmnopqrstuvwxyz";
    private final SecureRandom random = new SecureRandom();
    private final RestTemplate restTemplate = new RestTemplate();

    @Autowired(required = false)
    private JavaMailSender emailSender;

    @Value("${mail_reply_email:noreply@jobsifarish.com}")
    private String replyFromMail;

    @Value("${google.calendar.enabled:false}")
    private boolean googleCalendarApiEnabled;

    @Value("${google.calendar.client-id:}")
    private String googleClientId;

    @Value("${google.calendar.client-secret:}")
    private String googleClientSecret;

    @Value("${google.calendar.refresh-token:}")
    private String googleRefreshToken;

    @Value("${google.calendar.account-email:jobsifarish@gmail.com}")
    private String googleAccountEmail;

    @Override
    public synchronized void setRuntimeRefreshToken(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            this.googleRefreshToken = refreshToken.trim();
            this.googleCalendarApiEnabled = true;
            log.info("Runtime Google OAuth refresh token successfully updated and Google Calendar API enabled.");
        }
    }

    @Override
    public String createMeetingEvent(LiveSessionDO session) {
        String meetUrl = session.getMeetingUrl();
        if (meetUrl == null || meetUrl.isBlank()) {
            // Approach 1: Try automated real Google Meet link creation via Google Calendar API v3
            if (googleCalendarApiEnabled && hasValidGoogleCredentials()) {
                try {
                    meetUrl = createGoogleCalendarMeetEvent(session);
                    log.info("Google Calendar API generated real Meet URL for session {}: {}", session.getSessionId(), meetUrl);
                } catch (Exception e) {
                    log.error("Google Calendar API call failed for session {}: {}. Falling back to default video room.", session.getSessionId(), e.getMessage());
                    meetUrl = generateDefaultMeetUrl(session.getSessionId());
                }
            } else {
                if (googleCalendarApiEnabled) {
                    log.warn("Google Calendar is enabled but credentials (client-id/secret/refresh-token) are missing. Falling back to default room.");
                }
                meetUrl = generateDefaultMeetUrl(session.getSessionId());
            }
            session.setMeetingUrl(meetUrl);
        }

        // Generate iCalendar invite and dispatch async calendar invitation emails
        try {
            sendCalendarInviteEmailsAsync(session, meetUrl);
        } catch (Exception e) {
            log.warn("Could not dispatch calendar invite emails for session {}: {}", session.getSessionId(), e.getMessage());
        }

        return meetUrl;
    }

    private boolean hasValidGoogleCredentials() {
        return googleClientId != null && !googleClientId.isBlank()
                && googleClientSecret != null && !googleClientSecret.isBlank()
                && googleRefreshToken != null && !googleRefreshToken.isBlank();
    }

    private String createGoogleCalendarMeetEvent(LiveSessionDO session) throws Exception {
        String accessToken = fetchGoogleAccessToken();

        String url = "https://www.googleapis.com/calendar/v3/calendars/primary/events?conferenceDataVersion=1&sendUpdates=all";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        Instant startInstant = Instant.ofEpochMilli(session.getScheduledStartTime());
        Instant endInstant = Instant.ofEpochMilli(session.getScheduledEndTime());

        JSONObject body = new JSONObject();
        body.put("summary", "JobSifarish Mentorship: " + (session.getTopic() != null ? session.getTopic() : "1-on-1 Consultation"));
        body.put("description", "1-on-1 Mentorship session on JobSifarish between "
                + (session.getProvider() != null ? session.getProvider().getFullName() : "Mentor")
                + " and "
                + (session.getLearner() != null ? session.getLearner().getFullName() : "Learner"));

        JSONObject start = new JSONObject();
        start.put("dateTime", startInstant.toString());
        body.put("start", start);

        JSONObject end = new JSONObject();
        end.put("dateTime", endInstant.toString());
        body.put("end", end);

        // Attendees
        JSONArray attendees = new JSONArray();
        if (session.getProvider() != null && session.getProvider().getEmailAddress() != null) {
            JSONObject mentor = new JSONObject();
            mentor.put("email", session.getProvider().getEmailAddress());
            mentor.put("displayName", session.getProvider().getFullName());
            attendees.put(mentor);
        }
        if (session.getLearner() != null && session.getLearner().getEmailAddress() != null) {
            JSONObject learner = new JSONObject();
            learner.put("email", session.getLearner().getEmailAddress());
            learner.put("displayName", session.getLearner().getFullName());
            attendees.put(learner);
        }
        body.put("attendees", attendees);
        body.put("guestsCanModify", false);
        body.put("guestsCanInviteOthers", true);
        body.put("guestsCanSeeOtherGuests", true);

        // Conference data for Google Meet
        JSONObject confData = new JSONObject();
        JSONObject createReq = new JSONObject();
        createReq.put("requestId", "jobsifarish-session-" + session.getSessionId() + "-" + System.currentTimeMillis());
        JSONObject solution = new JSONObject();
        solution.put("type", "hangoutsMeet");
        createReq.put("conferenceSolutionKey", solution);
        confData.put("createRequest", createReq);
        body.put("conferenceData", confData);

        HttpEntity<String> entity = new HttpEntity<>(body.toString(), headers);
        ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            JSONObject resObj = new JSONObject(response.getBody());
            if (resObj.has("hangoutLink")) {
                return resObj.getString("hangoutLink");
            }
            if (resObj.has("conferenceData")) {
                JSONObject cData = resObj.getJSONObject("conferenceData");
                if (cData.has("entryPoints")) {
                    JSONArray entries = cData.getJSONArray("entryPoints");
                    for (int i = 0; i < entries.length(); i++) {
                        JSONObject entry = entries.getJSONObject(i);
                        if ("video".equalsIgnoreCase(entry.optString("entryPointType")) && entry.has("uri")) {
                            return entry.getString("uri");
                        }
                    }
                }
            }
        }

        throw new RuntimeException("Google Calendar event created but no conference URL found in response.");
    }

    private String fetchGoogleAccessToken() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("client_id", googleClientId);
        params.add("client_secret", googleClientSecret);
        params.add("refresh_token", googleRefreshToken);
        params.add("grant_type", "refresh_token");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(params, headers);
        ResponseEntity<String> response = restTemplate.postForEntity("https://oauth2.googleapis.com/token", request, String.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            JSONObject obj = new JSONObject(response.getBody());
            return obj.getString("access_token");
        }
        throw new RuntimeException("Failed to refresh Google OAuth access token: " + response.getStatusCode());
    }

    @Override
    public String generateIcsContent(LiveSessionDO session) {
        Instant startInstant = Instant.ofEpochMilli(session.getScheduledStartTime());
        Instant endInstant = Instant.ofEpochMilli(session.getScheduledEndTime());
        Instant now = Instant.now();

        String dtStart = ICS_DATE_FORMAT.format(startInstant);
        String dtEnd = ICS_DATE_FORMAT.format(endInstant);
        String dtStamp = ICS_DATE_FORMAT.format(now);

        String providerName = session.getProvider() != null ? session.getProvider().getFullName() : "Mentor";
        String providerEmail = session.getProvider() != null ? session.getProvider().getEmailAddress() : "mentor@jobsifarish.com";
        String learnerName = session.getLearner() != null ? session.getLearner().getFullName() : "Learner";
        String learnerEmail = session.getLearner() != null ? session.getLearner().getEmailAddress() : "learner@jobsifarish.com";
        String topic = session.getTopic() != null ? session.getTopic() : "Mentorship Consultation";
        String meetUrl = session.getMeetingUrl() != null ? session.getMeetingUrl() : generateDefaultMeetUrl(session.getSessionId());

        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//JobSifarish//Mentorship//EN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:REQUEST\r\n");
        sb.append("BEGIN:VEVENT\r\n");
        sb.append("UID:session-").append(session.getSessionId()).append("@jobsifarish.com\r\n");
        sb.append("DTSTAMP:").append(dtStamp).append("\r\n");
        sb.append("DTSTART:").append(dtStart).append("\r\n");
        sb.append("DTEND:").append(dtEnd).append("\r\n");
        sb.append("SUMMARY:JobSifarish Mentorship: ").append(escapeIcs(topic)).append("\r\n");
        sb.append("DESCRIPTION:1-on-1 Mentorship session on JobSifarish.\\nJoin Meeting: ").append(meetUrl).append("\r\n");
        sb.append("LOCATION:").append(meetUrl).append("\r\n");
        sb.append("STATUS:CONFIRMED\r\n");
        sb.append("ORGANIZER;CN=\"").append(escapeIcs(providerName)).append("\":mailto:").append(providerEmail).append("\r\n");
        sb.append("ATTENDEE;CUTYPE=INDIVIDUAL;ROLE=REQ-PARTICIPANT;PARTSTAT=ACCEPTED;CN=\"")
                .append(escapeIcs(providerName)).append("\":mailto:").append(providerEmail).append("\r\n");
        sb.append("ATTENDEE;CUTYPE=INDIVIDUAL;ROLE=REQ-PARTICIPANT;PARTSTAT=NEEDS-ACTION;RSVP=TRUE;CN=\"")
                .append(escapeIcs(learnerName)).append("\":mailto:").append(learnerEmail).append("\r\n");
        sb.append("CONFERENCE;VALUE=URI:").append(meetUrl).append("\r\n");
        sb.append("END:VEVENT\r\n");
        sb.append("END:VCALENDAR\r\n");

        return sb.toString();
    }

    @Async
    public void sendCalendarInviteEmailsAsync(LiveSessionDO session, String meetUrl) {
        if (emailSender == null) {
            log.info("JavaMailSender not available; skipping calendar invitation email dispatch.");
            return;
        }

        String icsData = generateIcsContent(session);
        String providerEmail = session.getProvider() != null ? session.getProvider().getEmailAddress() : null;
        String learnerEmail = session.getLearner() != null ? session.getLearner().getEmailAddress() : null;

        if (providerEmail != null) {
            sendSingleCalendarEmail(providerEmail, session, icsData, meetUrl, true);
        }
        if (learnerEmail != null) {
            sendSingleCalendarEmail(learnerEmail, session, icsData, meetUrl, false);
        }
    }

    private void sendSingleCalendarEmail(String recipientEmail, LiveSessionDO session, String icsData, String meetUrl, boolean isMentor) {
        try {
            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

            helper.setFrom(replyFromMail != null && !replyFromMail.isBlank() ? replyFromMail : "noreply@jobsifarish.com");
            helper.setTo(recipientEmail);
            helper.setSubject("Confirmed Session Invite: " + session.getTopic());

            String roomType = (meetUrl != null && meetUrl.contains("meet.google.com")) ? "Google Meet" : "Live Video Meeting";

            String bodyHtml = "<h3>Your 1-on-1 Mentorship Session is Confirmed!</h3>"
                    + "<p><strong>Topic:</strong> " + session.getTopic() + "</p>"
                    + "<p><strong>Role:</strong> " + (isMentor ? "Host (Mentor)" : "Learner") + "</p>"
                    + "<p><strong>" + roomType + " Link:</strong> <a href=\"" + meetUrl + "\">" + meetUrl + "</a></p>"
                    + "<p><i>(Mentor can also attach or change to a dedicated Google Meet room at any time from the mentor dashboard.)</i></p>"
                    + "<p>A calendar event invite (.ics) has been attached so you can add it directly to your calendar.</p>";

            helper.setText(bodyHtml, true);

            ByteArrayDataSource attachment = new ByteArrayDataSource(icsData.getBytes(StandardCharsets.UTF_8), "text/calendar; charset=UTF-8; method=REQUEST");
            helper.addAttachment("invite.ics", attachment);

            emailSender.send(message);
            log.info("Calendar invitation email sent to {}", recipientEmail);
        } catch (Exception e) {
            log.warn("Failed to send calendar invitation to {}: {}", recipientEmail, e.getMessage());
        }
    }

    private String generateDefaultMeetUrl(Long sessionId) {
        String token = (sessionId != null ? sessionId.toString() : "") + "-" + randomSegment(6);
        return "https://meet.jit.si/JobSifarish-Session-" + token;
    }

    private String randomSegment(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(MEET_CHARS.charAt(random.nextInt(MEET_CHARS.length())));
        }
        return sb.toString();
    }

    private String escapeIcs(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace(";", "\\;")
                   .replace(",", "\\,");
    }
}
