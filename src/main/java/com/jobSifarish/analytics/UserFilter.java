package com.jobSifarish.analytics;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.ReportPeriod;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Arrays;
import java.util.Locale;

/**
 * Extra user filters for analysis: when they joined, when they last used the site, activity, place, gender,
 * mentor or learner, payments, sessions, Google sign-in and how long they have been members. Bound from query
 * parameters; every field is optional.
 */
@Data
public class UserFilter {

    public static final long DAY_MS = 86_400_000L;

    /** Activity bands. "Last seen" = last-active time, or the last login for users with no activity recorded yet. */
    public enum Activity {
        ALL,
        /** Seen within the last {@code activeWithinDays} days. */
        ACTIVE,
        /** Not seen within the last {@code activeWithinDays} days (includes NEVER_RETURNED). */
        INACTIVE,
        /** Never seen more than 24 hours after signing up. */
        NEVER_RETURNED
    }

    public enum UserType { ALL, MENTOR, LEARNER }

    @Schema(description = "Joined on/after (Indian time): yyyy-MM-dd or yyyy-MM-ddTHH:mm")
    private String joinedFrom;
    @Schema(description = "Joined on/before (Indian time): yyyy-MM-dd (whole day) or yyyy-MM-ddTHH:mm")
    private String joinedTo;
    @Schema(description = "Last seen on/after: yyyy-MM-dd or yyyy-MM-ddTHH:mm")
    private String activeFrom;
    @Schema(description = "Last seen on/before: yyyy-MM-dd or yyyy-MM-ddTHH:mm")
    private String activeTo;
    @Schema(description = "ALL, ACTIVE (seen in the last activeWithinDays days), INACTIVE (not seen in them), NEVER_RETURNED (never seen more than 24 h after sign-up)")
    private String activity;
    @Schema(description = "Days that count as active (default 30, 1 to 3650)")
    private Integer activeWithinDays;
    @Schema(description = "City (exact, any letter case)")
    private String city;
    @Schema(description = "State (exact, any letter case)")
    private String state;
    @Schema(description = "Country (exact, any letter case)")
    private String country;
    @Schema(description = "Gender (exact, any letter case)")
    private String gender;
    @Schema(description = "ALL, MENTOR (verified mentors) or LEARNER (everyone else)")
    private String userType;
    @Schema(description = "true = made at least one successful payment; false = never")
    private Boolean hasPaid;
    @Schema(description = "true = booked at least one session as a learner; false = never")
    private Boolean hasBookedSession;
    @Schema(description = "true = signed up or linked with Google")
    private Boolean googleAccount;
    @Schema(description = "Member for at least this many days")
    private Integer memberForMinDays;
    @Schema(description = "Member for at most this many days")
    private Integer memberForMaxDays;

    /** The filter with its texts checked and turned into times, relative to {@code now}. */
    public Resolved resolve(long now) {
        int days = activeWithinDays == null ? 30 : activeWithinDays;
        if (days < 1 || days > 3650) throw BusinessException.badRequest("activeWithinDays must be 1 to 3650");
        if (memberForMinDays != null && memberForMinDays < 0 || memberForMaxDays != null && memberForMaxDays < 0) {
            throw BusinessException.badRequest("memberForMinDays / memberForMaxDays must not be negative");
        }
        Long jf = ReportPeriod.startMillis(joinedFrom, "joinedFrom");
        Long jt = ReportPeriod.endMillis(joinedTo, "joinedTo");
        Long af = ReportPeriod.startMillis(activeFrom, "activeFrom");
        Long at = ReportPeriod.endMillis(activeTo, "activeTo");
        if (jf != null && jt != null && jt < jf) throw BusinessException.badRequest("'joinedTo' must not be before 'joinedFrom'");
        if (af != null && at != null && at < af) throw BusinessException.badRequest("'activeTo' must not be before 'activeFrom'");
        return new Resolved(jf, jt, af, at, parse(Activity.class, activity, "activity"), days, now - days * DAY_MS,
                text(city), text(state), text(country), text(gender), parse(UserType.class, userType, "userType"),
                hasPaid, hasBookedSession, googleAccount,
                memberForMinDays == null ? null : now - memberForMinDays * DAY_MS,
                memberForMaxDays == null ? null : now - (memberForMaxDays + 1L) * DAY_MS + 1);
    }

    /**
     * Checked filter. {@code activeSince}: seen at or after this counts as active. {@code joinedOnOrBefore} /
     * {@code joinedOnOrAfter}: from the member-for limits.
     */
    public record Resolved(Long joinedFrom, Long joinedTo, Long activeFrom, Long activeTo, Activity activity,
                           int activeWithinDays, long activeSince, String city, String state, String country, String gender,
                           UserType userType, Boolean hasPaid, Boolean hasBookedSession, Boolean googleAccount,
                           Long joinedOnOrBefore, Long joinedOnOrAfter) {

        /** No filter at all, active = last 30 days. */
        public static Resolved none(long now) {
            return new UserFilter().resolve(now);
        }

        public Resolved withActivity(Activity a) {
            return new Resolved(joinedFrom, joinedTo, activeFrom, activeTo, a, activeWithinDays, activeSince, city, state,
                    country, gender, userType, hasPaid, hasBookedSession, googleAccount, joinedOnOrBefore, joinedOnOrAfter);
        }
    }

    private static String text(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String param) {
        E[] all = type.getEnumConstants();
        if (value == null || value.isBlank()) return all[0];
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid " + param + " '" + value + "'. Allowed: " + Arrays.toString(all));
        }
    }
}
