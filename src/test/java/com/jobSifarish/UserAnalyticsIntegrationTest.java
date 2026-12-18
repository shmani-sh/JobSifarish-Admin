package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.analytics.UserDailyActivityDAO;
import com.jobSifarish.analytics.UserDailyActivityDO;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * User analytics on H2. Users live in the made-up city "Analytown" and joined in June 2020, so other tests' users
 * never match the filters or fall into the periods.
 *
 * <pre>
 *  U1  joined 1 Jun 2020 10:00  last active 2 days ago      mentor, Google, e-mail verified   45 min on site (2 days)
 *  U2  joined 1 Jun 2020 15:30  last login 1 h after joining (never returned)
 *  U3  joined 3 Jun 2020 09:00  last active 60 days ago                                       40 min on site (1 day)
 *  U4  joined 10 Jun 2020       no activity, last login yesterday (active by login), blocked
 *  U5  joined 10 days ago       active 1 hour ago
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserAnalyticsIntegrationTest {

    private static final String PASS = "Str0ng!Passw0rd";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long DAY = 86_400_000L;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;
    @Autowired UserDAO userDAO;
    @Autowired UserDailyActivityDAO activityDAO;

    private static UserDO u1, u2, u3, u4, u5;

    @BeforeEach
    void setup() {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        staff("ua.admin@test.local", AdminRole.ADMIN);
        staff("ua.finance@test.local", AdminRole.FINANCE);
        staff("ua.ops@test.local", AdminRole.OPERATIONS);
        if (u1 != null) return;

        long now = System.currentTimeMillis();
        u1 = user("ua.u1@test.local", june(1, 10, 0), now - 2 * DAY, null, true, true);
        u2 = user("ua.u2@test.local", june(1, 15, 30), null, june(1, 16, 30), false, false);
        u3 = user("ua.u3@test.local", june(3, 9, 0), now - 60 * DAY, null, false, false);
        u4 = user("ua.u4@test.local", june(10, 12, 0), null, now - DAY, false, false);
        u4.setUserBlocked(true);
        u4 = userDAO.save(u4);
        u5 = user("ua.u5@test.local", now - 10 * DAY, now - 3_600_000L, null, false, false);

        LocalDate today = LocalDate.now(IST);
        activity(u1, today.minusDays(1), 30);
        activity(u1, today.minusDays(2), 15);
        activity(u3, today.minusDays(2), 40);
    }

    private static long june(int day, int hour, int minute) {
        return LocalDateTime.of(2020, 6, day, hour, minute).atZone(IST).toInstant().toEpochMilli();
    }

    private UserDO user(String email, long joined, Long lastActive, Long lastLogin, boolean mentor, boolean google) {
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName("Analytics " + email.substring(3, 5).toUpperCase());
        u.setMobileNumber("97" + String.format("%08d", (long) (Math.random() * 100_000_000L)));
        u.setPassword(encoder.encode(PASS));
        u.setUserRole(Role.USER);
        u.setEmailVerified(mentor);
        u.setMentorVerified(mentor);
        u.setGoogleId(google ? "g-" + email : null);
        u.setCity("Analytown");
        u.setState("Testpradesh");
        u.setCreatedAt(joined);
        u.setLastActiveAt(lastActive);
        u.setLastLoginAt(lastLogin);
        return userDAO.save(u);
    }

    private void activity(UserDO u, LocalDate day, int minutes) {
        activityDAO.save(UserDailyActivityDO.builder().userId(u.getUserId()).activityDate(day).activeMinutes(minutes)
                .firstSeenAt(day.atTime(10, 0).atZone(IST).toInstant().toEpochMilli())
                .lastSeenAt(day.atTime(11, 0).atZone(IST).toInstant().toEpochMilli()).build());
    }

    private void staff(String email, AdminRole role) {
        if (adminUserDAO.findByEmailAddressIgnoreCase(email).isPresent()) return;
        adminUserDAO.save(AdminUserModel.builder().emailAddress(email).fullName(role.name())
                .password(encoder.encode(PASS)).role(role).employmentStatus("ACTIVE").isActive(true)
                .isUserBlocked(false).isDeleted(false).createdAt(System.currentTimeMillis()).build());
    }

    private String jwt(String email) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + email + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();
    }

    private JsonNode call(String token, String url) throws Exception {
        MvcResult res = mvc.perform(get(url).header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private int statusOf(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    private static List<String> emails(JsonNode page) {
        List<String> out = new ArrayList<>();
        page.path("data").forEach(n -> out.add(n.path("email").asText()));
        return out;
    }

    @Test
    void userList_filtersByActivityJoinedAndMembership() throws Exception {
        String t = jwt("ua.ops@test.local");
        String base = "/api/admin/platform-users?city=analytown&noOfRecords=50";

        assertThat(emails(call(t, base + "&activity=ACTIVE"))).containsExactlyInAnyOrder("ua.u1@test.local", "ua.u4@test.local", "ua.u5@test.local");
        assertThat(emails(call(t, base + "&activity=INACTIVE"))).containsExactlyInAnyOrder("ua.u2@test.local", "ua.u3@test.local");
        assertThat(emails(call(t, base + "&activity=NEVER_RETURNED"))).containsExactly("ua.u2@test.local");
        assertThat(emails(call(t, base + "&activity=ACTIVE&activeWithinDays=90"))).hasSize(4);
        assertThat(emails(call(t, base + "&joinedFrom=2020-06-01T12:00&joinedTo=2020-06-03")))
                .containsExactlyInAnyOrder("ua.u2@test.local", "ua.u3@test.local");
        assertThat(emails(call(t, base + "&memberForMaxDays=30"))).containsExactly("ua.u5@test.local");
        assertThat(emails(call(t, base + "&memberForMinDays=365&userType=MENTOR&googleAccount=true"))).containsExactly("ua.u1@test.local");
        assertThat(emails(call(t, base + "&hasPaid=false&hasBookedSession=false"))).hasSize(5);

        JsonNode sorted = call(t, base + "&sortBy=memberFor&sortDir=DESC");
        assertThat(emails(sorted).get(0)).isEqualTo("ua.u1@test.local"); // member the longest
        JsonNode first = sorted.path("data").get(0);
        assertThat(first.path("memberFor").asText()).contains("year");
        assertThat(first.path("daysSinceActive").asLong()).isEqualTo(2);
        JsonNode u4 = call(t, base + "&activity=ACTIVE&sortBy=joined&sortDir=ASC").path("data").get(1);
        assertThat(u4.path("email").asText()).isEqualTo("ua.u4@test.local");
        assertThat(u4.path("lastActiveAt").asLong()).isEqualTo(u4.path("lastLoginAt").asLong()); // falls back to the login

        assertThat(statusOf(t, base + "&activity=SLEEPING")).isEqualTo(400);
        assertThat(statusOf(t, base + "&joinedFrom=01-06-2020")).isEqualTo(400);
    }

    @Test
    void counts_byActivityTypeAndMembership() throws Exception {
        JsonNode c = call(jwt("ua.ops@test.local"), "/api/admin/analytics/users/summary?city=Analytown").path("data");
        assertThat(c.path("total").asLong()).isEqualTo(5);
        assertThat(c.path("active").asLong()).isEqualTo(3);
        assertThat(c.path("inactive").asLong()).isEqualTo(2);
        assertThat(c.path("neverReturned").asLong()).isEqualTo(1);
        assertThat(c.path("activeWithinDays").asInt()).isEqualTo(30);
        assertThat(c.path("blocked").asLong()).isEqualTo(1);
        assertThat(c.path("mentors").asLong()).isEqualTo(1);
        assertThat(c.path("learners").asLong()).isEqualTo(4);
        assertThat(c.path("googleAccounts").asLong()).isEqualTo(1);
        assertThat(c.path("memberFor").path("UNDER_1_MONTH").asLong()).isEqualTo(1);
        assertThat(c.path("memberFor").path("OVER_1_YEAR").asLong()).isEqualTo(4);

        JsonNode blocked = call(jwt("ua.ops@test.local"), "/api/admin/analytics/users/summary?city=Analytown&status=BLOCKED").path("data");
        assertThat(blocked.path("total").asLong()).isEqualTo(1);
    }

    @Test
    void signups_byDayByHour_andWithATime() throws Exception {
        String t = jwt("ua.finance@test.local");
        JsonNode days = call(t, "/api/admin/analytics/users/signups?from=2020-06-01&to=2020-06-03").path("data");
        assertThat(days.path("newUsers").asLong()).isEqualTo(3);
        assertThat(days.path("buckets")).hasSize(3);
        assertThat(days.path("buckets").get(0).path("count").asLong()).isEqualTo(2);
        assertThat(days.path("buckets").get(1).path("count").asLong()).isZero();
        assertThat(days.path("buckets").get(2).path("count").asLong()).isEqualTo(1);
        assertThat(days.path("becameMentors").asLong()).isEqualTo(1);
        assertThat(days.path("neverReturned").asLong()).isEqualTo(1);
        assertThat(days.path("byCity").path("Analytown").asLong()).isEqualTo(3);

        JsonNode hours = call(t, "/api/admin/analytics/users/signups?from=2020-06-01T09:00&to=2020-06-01T16:00&groupBy=HOUR").path("data");
        assertThat(hours.path("period").path("from").asText()).isEqualTo("2020-06-01T09:00");
        assertThat(hours.path("period").path("to").asText()).isEqualTo("2020-06-01T16:00");
        assertThat(hours.path("buckets")).hasSize(8);
        assertThat(hours.path("buckets").get(0).path("label").asText()).isEqualTo("2020-06-01 09:00");
        assertThat(hours.path("buckets").get(1).path("count").asLong()).isEqualTo(1); // 10:00
        assertThat(hours.path("buckets").get(6).path("count").asLong()).isEqualTo(1); // 15:30

        JsonNode afterTen = call(t, "/api/admin/analytics/users/signups?from=2020-06-01T10:30&to=2020-06-01").path("data");
        assertThat(afterTen.path("newUsers").asLong()).isEqualTo(1);

        assertThat(statusOf(t, "/api/admin/analytics/users/signups?from=2020-06-02&to=2020-06-01")).isEqualTo(400);
        assertThat(statusOf(t, "/api/admin/analytics/users/signups?period=ALL&groupBy=HOUR")).isEqualTo(400); // too many points
    }

    @Test
    void timeOnSite_wholePlatform_perUser_andRanking() throws Exception {
        String t = jwt("ua.ops@test.local");
        JsonNode u = call(t, "/api/admin/analytics/usage?period=LAST_7_DAYS").path("data");
        assertThat(u.path("totalMinutes").asLong()).isEqualTo(85);
        assertThat(u.path("totalTime").asText()).isEqualTo("1 h 25 min");
        assertThat(u.path("activeUsers").asLong()).isEqualTo(2);
        assertThat(u.path("activeUserDays").asLong()).isEqualTo(3);
        assertThat(u.path("buckets")).hasSize(7);
        assertThat(statusOf(t, "/api/admin/analytics/usage?groupBy=HOUR")).isEqualTo(400);

        JsonNode one = call(t, "/api/admin/analytics/users/" + HashIdUtil.encode(u1.getUserId()) + "/usage?period=LAST_7_DAYS&groupBy=WEEK").path("data");
        assertThat(one.path("totalMinutes").asLong()).isEqualTo(45);
        assertThat(one.path("avgMinutesPerActiveDay").asDouble()).isEqualTo(22.5);

        JsonNode ranking = call(t, "/api/admin/analytics/usage/users?period=LAST_7_DAYS");
        assertThat(emails(ranking)).containsExactly("ua.u1@test.local", "ua.u3@test.local");
        assertThat(ranking.path("data").get(0).path("time").asText()).isEqualTo("45 min");
        assertThat(emails(call(t, "/api/admin/analytics/usage/users?period=LAST_7_DAYS&sortBy=LAST_ACTIVE")).get(0)).isEqualTo("ua.u1@test.local");
        assertThat(emails(call(t, "/api/admin/analytics/usage/users?period=LAST_7_DAYS&query=u3"))).containsExactly("ua.u3@test.local");

        assertThat(statusOf(jwt("ua.finance@test.local"), "/api/admin/analytics/usage/users")).isEqualTo(403);
    }

    @Test
    void overview_paymentsOnlyForAdminAndFinance() throws Exception {
        String url = "/api/admin/analytics/overview?from=2020-06-01&to=2020-06-30";
        JsonNode fin = call(jwt("ua.finance@test.local"), url).path("data");
        assertThat(fin.path("users").path("newUsers").asLong()).isEqualTo(4);
        assertThat(fin.path("payments").path("totals").isObject()).isTrue();
        assertThat(fin.path("jobs").path("jobsPosted").asLong()).isZero();

        JsonNode ops = call(jwt("ua.ops@test.local"), url).path("data");
        assertThat(ops.path("users").path("newUsers").asLong()).isEqualTo(4);
        assertThat(ops.has("payments")).isFalse();
    }

    @Test
    void csvDownload_adminOnly_andAudited() throws Exception {
        String url = "/api/admin/analytics/users/export.csv?city=Analytown";
        assertThat(statusOf(jwt("ua.ops@test.local"), url)).isEqualTo(403);

        long before = auditLogDAO.count();
        MvcResult res = mvc.perform(get(url).header("Authorization", "Bearer " + jwt("ua.admin@test.local")))
                .andExpect(status().isOk()).andReturn();
        String csv = res.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] lines = csv.split("\r\n");
        assertThat(lines).hasSize(6);
        assertThat(lines[0]).contains("Member for").contains("Time on site, last 30 days (minutes)");
        String u1Line = List.of(lines).stream().filter(l -> l.contains("ua.u1@test.local")).findFirst().orElseThrow();
        assertThat(u1Line).contains(",Active,45,");
        assertThat(List.of(lines).stream().filter(l -> l.contains("ua.u2@test.local")).findFirst().orElseThrow()).contains("Never returned");
        assertThat(auditLogDAO.count()).isGreaterThan(before);
        assertThat(auditLogDAO.findAll()).anyMatch(a -> "USER_REPORT_EXPORTED".equals(a.getAction()));
    }
}
