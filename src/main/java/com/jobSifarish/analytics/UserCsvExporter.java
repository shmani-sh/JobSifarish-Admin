package com.jobSifarish.analytics;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.PaymentCsvExporter;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** The filtered user list as a CSV for Excel / Google Sheets (UTF-8 with BOM, formulas neutralised). */
@Service
@RequiredArgsConstructor
public class UserCsvExporter {

    static final int MAX_ROWS = 50_000;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ReportPeriod.IST);

    private final UserDAO userDAO;
    private final UserAnalyticsService analytics;

    @Transactional(readOnly = true)
    public PaymentCsvExporter.CsvFile users(Specification<UserDO> spec, UserFilter.Resolved f, long now) {
        long count = userDAO.count(spec);
        if (count > MAX_ROWS) {
            throw BusinessException.badRequest("This download would have " + count + " rows (the limit is " + MAX_ROWS
                    + "). Add more filters.");
        }
        List<UserDO> users = userDAO.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("userId")));
        LocalDate today = Instant.ofEpochMilli(now).atZone(ReportPeriod.IST).toLocalDate();
        int days = f.activeWithinDays();
        Map<Long, Long> minutes = analytics.minutesOf(users.stream().map(UserDO::getUserId).toList(), today.minusDays(days - 1L), today);

        StringBuilder csv = new StringBuilder("\uFEFF");
        PaymentCsvExporter.line(csv, "User ID", "Name", "Email", "Phone", "Role", "City", "State", "Country", "Gender",
                "Mentor", "Email verified", "Google account", "Joined on (IST)", "Member for", "Last active (IST)",
                "Days since active", "Activity (last " + days + " days)", "Time on site, last " + days + " days (minutes)",
                "Blocked", "Deleted");
        for (UserDO u : users) {
            Long seen = Membership.lastSeen(u.getLastActiveAt(), u.getLastLoginAt());
            Long sinceSeen = Membership.daysSince(seen, now);
            String activity = seen == null || u.getCreatedAt() != null && seen <= u.getCreatedAt() + UserFilter.DAY_MS
                    ? "Never returned" : seen >= f.activeSince() ? "Active" : "Inactive";
            PaymentCsvExporter.line(csv,
                    com.jobSifarish.util.HashIdUtil.encode(u.getUserId()), u.getFullName(), u.getEmailAddress(), u.getMobileNumber(),
                    u.getUserRole() == null ? null : u.getUserRole().name(), u.getCity(), u.getState(), u.getCountry(), u.getGender(),
                    yes(u.isMentorVerified()), yes(u.isEmailVerified()), yes(u.getGoogleId() != null),
                    when(u.getCreatedAt()), Membership.text(u.getCreatedAt(), now), when(seen),
                    sinceSeen == null ? null : String.valueOf(sinceSeen), activity,
                    String.valueOf(minutes.getOrDefault(u.getUserId(), 0L)),
                    yes(u.isUserBlocked()), yes(u.isDeleted()));
        }
        String name = "jobsifarish-users_" + today + ".csv";
        return new PaymentCsvExporter.CsvFile(name, csv.toString().getBytes(StandardCharsets.UTF_8), users.size());
    }

    private static String yes(boolean b) {
        return b ? "Yes" : "No";
    }

    private static String when(Long millis) {
        return millis == null ? null : WHEN.format(Instant.ofEpochMilli(millis));
    }
}
