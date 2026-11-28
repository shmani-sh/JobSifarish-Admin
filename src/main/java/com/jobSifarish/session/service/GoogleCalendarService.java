package com.jobSifarish.session.service;

import com.jobSifarish.session.entity.LiveSessionDO;

public interface GoogleCalendarService {

    /**
     * Creates a Google Calendar event representation with Google Meet link and attendees.
     * When Google API is enabled, calls Google Calendar API v3 to generate a genuine Google Meet room.
     * Generates RFC 5545 iCalendar (.ics) invite and sends email invitations.
     *
     * @param session the live session
     * @return the generated or provisioned Google Meet URL
     */
    String createMeetingEvent(LiveSessionDO session);

    /**
     * Generates standard RFC 5545 .ics file content for a session.
     */
    String generateIcsContent(LiveSessionDO session);

    /**
     * Dynamically sets or updates the runtime Google OAuth refresh token.
     */
    void setRuntimeRefreshToken(String refreshToken);
}
