package com.jobSifarish.analytics;

import com.jobSifarish.analytics.dto.*;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.report.PaymentOutcome;
import com.jobSifarish.payment.report.PaymentReportService;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.payment.report.TimeBuckets;
import com.jobSifarish.payment.report.dto.PeriodInfo;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.service.impl.UserAdminServiceImpl;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.specification.UserSpecifications;
import com.jobSifarish.specification.criteria.UserCriteria;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * User analytics for the admin panel: counts by activity and type, new sign-ups, time spent on the site, and a
 * platform overview of any period (users to payments).
 *
 * <p>"Last seen" is the last-active time the user backend records on signed-in requests, or the last login for
 * users with nothing recorded yet. Time on site comes from the website's once-a-minute signal and is kept per day
 * (Indian time), so it only exists from the day that tracking went live.
 */
@Service
@RequiredArgsConstructor
public class UserAnalyticsService {

    private static final long MONTH_MS = 30 * UserFilter.DAY_MS;

    private final UserDAO userDAO;
    private final UserDailyActivityDAO activityDAO;
    private final PaymentReportService paymentReportService;

    @PersistenceContext
    private EntityManager em;

    // ---------------------------------------------------------------- user counts

    /** Base filter of the user list: search, role, account status, mentor / e-mail verified, plus the analysis filters. */
    public static Specification<UserDO> users(String query, String role, String status, Boolean mentorVerified,
                                              Boolean emailVerified, UserFilter.Resolved f) {
        UserCriteria criteria = new UserCriteria(query, UserAdminServiceImpl.parseRole(role),
                UserCriteria.AccountState.parse(status), mentorVerified, emailVerified);
        return Specification.allOf(UserSpecifications.matching(criteria), UserSpecifications.filter(f));
    }

    @Transactional(readOnly = true)
    public UserCountsDTO counts(Specification<UserDO> base, UserFilter.Resolved f, long now) {
        long total = userDAO.count(base);
        long active = count(base, UserSpecifications.activity(UserFilter.Activity.ACTIVE, f.activeSince()));
        long never = count(base, UserSpecifications.activity(UserFilter.Activity.NEVER_RETURNED, f.activeSince()));
        long mentors = count(base, UserSpecifications.userType(UserFilter.UserType.MENTOR));

        Map<String, Long> memberFor = new LinkedHashMap<>();
        memberFor.put("UNDER_1_MONTH", count(base, UserSpecifications.between("createdAt", now - MONTH_MS + 1, null)));
        memberFor.put("1_TO_3_MONTHS", count(base, UserSpecifications.between("createdAt", now - 3 * MONTH_MS + 1, now - MONTH_MS)));
        memberFor.put("3_TO_6_MONTHS", count(base, UserSpecifications.between("createdAt", now - 6 * MONTH_MS + 1, now - 3 * MONTH_MS)));
        memberFor.put("6_TO_12_MONTHS", count(base, UserSpecifications.between("createdAt", now - 365 * UserFilter.DAY_MS + 1, now - 6 * MONTH_MS)));
        memberFor.put("OVER_1_YEAR", count(base, UserSpecifications.between("createdAt", null, now - 365 * UserFilter.DAY_MS)));

        return new UserCountsDTO(total, active, total - active, never, f.activeWithinDays(),
                count(base, (root, q, cb) -> cb.isTrue(root.get("isUserBlocked"))),
                count(base, (root, q, cb) -> cb.isTrue(root.get("isDeleted"))),
                mentors, total - mentors,
                count(base, (root, q, cb) -> cb.isTrue(root.get("isEmailVerified"))),
                count(base, UserSpecifications.googleAccount(true)),
                count(base, UserSpecifications.hasPaid(true)),
                count(base, UserSpecifications.hasBookedSession(true)),
                memberFor);
    }

    private long count(Specification<UserDO> base, Specification<UserDO> extra) {
        return userDAO.count(Specification.allOf(base, extra));
    }

    // ---------------------------------------------------------------- new users

    @Transactional(readOnly = true)
    public SignupReportDTO signups(ReportPeriod period, String groupBy, long now) {
        TimeBuckets.GroupBy group = TimeBuckets.parse(groupBy);
        long from = period.fromMillis();
        if (period.isAllTime()) {
            Long first = em.createQuery("select min(u.createdAt) from UserDO u where u.userRole <> :admin", Long.class)
                    .setParameter("admin", Role.ADMIN).getSingleResult();
            from = first == null ? ReportPeriod.startOf(period.toDate()) : ReportPeriod.startOf(day(first));
        }
        List<TimeBuckets.Bucket> ranges = TimeBuckets.of(group, from, period.toMillis());
        long[] counts = new long[ranges.size()];

        List<Object[]> rows = em.createQuery("select u.createdAt, u.isEmailVerified, u.googleId, u.mentorVerified, u.state, u.city, "
                        + "u.lastActiveAt, u.lastLoginAt from UserDO u where u.userRole <> :admin and u.createdAt between :from and :to",
                        Object[].class)
                .setParameter("admin", Role.ADMIN).setParameter("from", from).setParameter("to", period.toMillis())
                .getResultList();

        long verified = 0, google = 0, mentors = 0, activeNow = 0, never = 0;
        Map<String, Long> byState = new HashMap<>();
        Map<String, Long> byCity = new HashMap<>();
        for (Object[] r : rows) {
            Long createdAt = (Long) r[0];
            int i = TimeBuckets.indexOf(ranges, createdAt);
            if (i >= 0) counts[i]++;
            if (Boolean.TRUE.equals(r[1])) verified++;
            if (r[2] != null) google++;
            if (Boolean.TRUE.equals(r[3])) mentors++;
            Long seen = Membership.lastSeen((Long) r[6], (Long) r[7]);
            if (seen != null && seen >= now - 30 * UserFilter.DAY_MS) activeNow++;
            if (seen == null || createdAt == null || seen <= createdAt + UserFilter.DAY_MS) never++;
            byState.merge(place((String) r[4]), 1L, Long::sum);
            byCity.merge(place((String) r[5]), 1L, Long::sum);
        }
        List<CountBucketDTO> buckets = new ArrayList<>(ranges.size());
        for (int i = 0; i < ranges.size(); i++) {
            TimeBuckets.Bucket b = ranges.get(i);
            buckets.add(new CountBucketDTO(b.label(), b.from(), b.to(), counts[i]));
        }
        return new SignupReportDTO(info(period, ranges), group.name(), rows.size(), verified, google, mentors, activeNow, never,
                top(byState), top(byCity), buckets);
    }

    private static String place(String s) {
        return s == null || s.isBlank() ? "Not given" : s.trim();
    }

    private static Map<String, Long> top(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(10)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    // ---------------------------------------------------------------- time on site

    @Transactional(readOnly = true)
    public UsageReportDTO usage(ReportPeriod period, String groupBy, UserDO user) {
        TimeBuckets.GroupBy group = TimeBuckets.parse(groupBy);
        if (group == TimeBuckets.GroupBy.HOUR) {
            throw BusinessException.badRequest("Time on site is counted per day, so groupBy=HOUR is not available. Use DAY, WEEK, MONTH or YEAR.");
        }
        LocalDate first = period.fromDate();
        if (period.isAllTime()) {
            LocalDate earliest = user == null ? activityDAO.firstDay() : activityDAO.firstDayOf(user.getUserId());
            first = earliest == null ? period.toDate() : earliest;
        }
        LocalDate last = period.toDate();
        List<TimeBuckets.Bucket> ranges = TimeBuckets.of(group, ReportPeriod.startOf(first), ReportPeriod.endOf(last));
        long[] minutes = new long[ranges.size()];
        List<Set<Long>> users = new ArrayList<>();
        for (int i = 0; i < ranges.size(); i++) users.add(new HashSet<>());

        Set<Long> allUsers = new HashSet<>();
        long total = 0, userDays = 0;
        Iterable<Object[]> rows = user == null
                ? activityDAO.rows(first, last)
                : activityDAO.findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(user.getUserId(), first, last).stream()
                        .map(a -> new Object[]{a.getUserId(), a.getActivityDate(), a.getActiveMinutes()}).toList();
        for (Object[] r : rows) {
            Long uid = (Long) r[0];
            int m = ((Number) r[2]).intValue();
            int i = TimeBuckets.indexOf(ranges, ReportPeriod.startOf((LocalDate) r[1]));
            if (i < 0) continue;
            minutes[i] += m;
            users.get(i).add(uid);
            allUsers.add(uid);
            total += m;
            userDays++;
        }
        List<UsageReportDTO.Bucket> buckets = new ArrayList<>(ranges.size());
        for (int i = 0; i < ranges.size(); i++) {
            TimeBuckets.Bucket b = ranges.get(i);
            buckets.add(new UsageReportDTO.Bucket(b.label(), b.from(), b.to(), minutes[i], duration(minutes[i]), users.get(i).size()));
        }
        PeriodInfo info = new PeriodInfo(period.name(), first.toString(), last.toString());
        return new UsageReportDTO(info, group.name(), user == null ? null : HashIdUtil.encode(user.getUserId()),
                total, duration(total), allUsers.size(), userDays, avg(total, allUsers.size()), avg(total, userDays), buckets);
    }

    /** Users ranked by time on site in the period. sortBy: MINUTES (default), DAYS, AVG_PER_DAY, LAST_ACTIVE. */
    @Transactional(readOnly = true)
    public Page<UserUsageRowDTO> topUsers(ReportPeriod period, String sortBy, String query, int pageNo, int size, long now) {
        LocalDate first = period.isAllTime() ? Optional.ofNullable(activityDAO.firstDay()).orElse(period.toDate()) : period.fromDate();
        List<Object[]> rows = new ArrayList<>(activityDAO.perUser(first, period.toDate()));

        Map<Long, UserDO> people = new HashMap<>();
        for (UserDO u : userDAO.findAllById(rows.stream().map(r -> (Long) r[0]).toList())) people.put(u.getUserId(), u);
        String q = query == null || query.isBlank() ? null : query.trim().toLowerCase(Locale.ROOT);
        rows.removeIf(r -> {
            UserDO u = people.get((Long) r[0]);
            return u == null || q != null && !(contains(u.getFullName(), q) || contains(u.getEmailAddress(), q));
        });

        Function<Object[], Long> mins = r -> ((Number) r[1]).longValue();
        Function<Object[], Long> days = r -> ((Number) r[2]).longValue();
        Comparator<Object[]> order = switch (sortBy == null ? "MINUTES" : sortBy.trim().toUpperCase(Locale.ROOT)) {
            case "MINUTES" -> Comparator.comparing(mins);
            case "DAYS" -> Comparator.comparing(days);
            case "AVG_PER_DAY" -> Comparator.comparingDouble(r -> avg(mins.apply(r), days.apply(r)));
            case "LAST_ACTIVE" -> Comparator.comparing(r -> r[3] == null ? 0L : (Long) r[3]);
            default -> throw BusinessException.badRequest("Invalid sortBy '" + sortBy + "'. Allowed: MINUTES, DAYS, AVG_PER_DAY, LAST_ACTIVE");
        };
        rows.sort(order.reversed().thenComparing(r -> (Long) r[0]));

        Pageable pageable = Paging.of(pageNo, size, 20, org.springframework.data.domain.Sort.unsorted());
        int fromIndex = (int) Math.min(pageable.getOffset(), rows.size());
        int toIndex = Math.min(fromIndex + pageable.getPageSize(), rows.size());
        List<UserUsageRowDTO> page = rows.subList(fromIndex, toIndex).stream().map(r -> {
            UserDO u = people.get((Long) r[0]);
            long m = mins.apply(r), d = days.apply(r);
            return new UserUsageRowDTO(HashIdUtil.encode(u.getUserId()), u.getUserId(), u.getFullName(), u.getEmailAddress(),
                    u.isMentorVerified(), m, duration(m), d, avg(m, d), (Long) r[4],
                    Membership.lastSeen(u.getLastActiveAt(), u.getLastLoginAt()), u.getCreatedAt(), Membership.text(u.getCreatedAt(), now));
        }).toList();
        return new PageImpl<>(page, pageable, rows.size());
    }

    /** Minutes on site per user over the given days (for the CSV). */
    @Transactional(readOnly = true)
    public Map<Long, Long> minutesOf(Collection<Long> userIds, LocalDate from, LocalDate to) {
        Map<Long, Long> out = new HashMap<>();
        if (userIds.isEmpty()) return out;
        List<Long> ids = new ArrayList<>(userIds);
        for (int i = 0; i < ids.size(); i += 1000) {
            for (Object[] r : activityDAO.minutesOf(ids.subList(i, Math.min(i + 1000, ids.size())), from, to)) {
                out.put((Long) r[0], ((Number) r[1]).longValue());
            }
        }
        return out;
    }

    private static boolean contains(String text, String q) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(q);
    }

    // ---------------------------------------------------------------- platform overview

    @Transactional(readOnly = true)
    public PlatformOverviewDTO overview(ReportPeriod period, boolean withPayments) {
        long from = period.fromMillis(), to = period.toMillis();
        LocalDate firstDay = period.isAllTime() ? LocalDate.of(2000, 1, 1) : period.fromDate();

        Object[] usage = em.createQuery("select count(distinct a.userId), coalesce(sum(a.activeMinutes), 0) from UserDailyActivityDO a "
                        + "where a.activityDate between :from and :to", Object[].class)
                .setParameter("from", firstDay).setParameter("to", period.toDate()).getSingleResult();
        long minutes = ((Number) usage[1]).longValue();

        PlatformOverviewDTO.Users users = new PlatformOverviewDTO.Users(
                count("select count(u) from UserDO u where u.userRole <> :admin and u.createdAt between :from and :to", from, to, "admin", Role.ADMIN),
                ((Number) usage[0]).longValue(), minutes, duration(minutes),
                count("select count(r) from RequestedUserForLiveSessionApprovalDO r where r.requestedTime between :from and :to", from, to),
                count("select count(r) from RequestedUserForLiveSessionApprovalDO r where r.status = 'APPROVED' and r.reviewedTime between :from and :to", from, to));
        PlatformOverviewDTO.Jobs jobs = new PlatformOverviewDTO.Jobs(
                count("select count(j) from JobDO j where j.createdAt between :from and :to", from, to),
                count("select count(a) from ApplyJobDO a where a.appliedDate between :from and :to", from, to));
        PlatformOverviewDTO.Sessions sessions = new PlatformOverviewDTO.Sessions(
                count("select count(s) from LiveSessionDO s where s.createdAt between :from and :to", from, to),
                count("select count(s) from LiveSessionDO s where s.status = :st and s.scheduledStartTime between :from and :to", from, to, "st", SessionStatus.COMPLETED),
                count("select count(s) from LiveSessionDO s where s.cancelledAt between :from and :to", from, to));
        PlatformOverviewDTO.Safety safety = new PlatformOverviewDTO.Safety(
                count("select count(r) from ReportUserDO r where r.reportTime between :from and :to", from, to),
                count("select count(r) from JobReportDO r where r.reportedTime between :from and :to", from, to),
                count("select count(p) from PaymentDO p where p.disputeRaisedAt between :from and :to", from, to),
                count("select count(c) from ContactUsDO c where c.createTime between :from and :to", from, to),
                count("select count(t) from PortalReviewDO t where t.createdAt between :from and :to", from, to));
        return new PlatformOverviewDTO(PeriodInfo.of(period), users, jobs, sessions, safety,
                withPayments ? paymentReportService.summary(period, Set.<PaymentOutcome>of()) : null);
    }

    /** Runs a fixed count query (never built from user input) over [from, to]. */
    private long count(String jpql, long from, long to, Object... extra) {
        var q = em.createQuery(jpql, Long.class).setParameter("from", from).setParameter("to", to);
        for (int i = 0; i + 1 < extra.length; i += 2) q.setParameter((String) extra[i], extra[i + 1]);
        Long n = q.getSingleResult();
        return n == null ? 0 : n;
    }

    // ---------------------------------------------------------------- helpers

    private static LocalDate day(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ReportPeriod.IST).toLocalDate();
    }

    private static PeriodInfo info(ReportPeriod period, List<TimeBuckets.Bucket> ranges) {
        return period.isAllTime() && !ranges.isEmpty()
                ? new PeriodInfo(period.name(), ranges.get(0).from(), ranges.get(ranges.size() - 1).to())
                : PeriodInfo.of(period);
    }

    static double avg(long total, long n) {
        return n == 0 ? 0.0 : Math.round(total * 10.0 / n) / 10.0;
    }

    /** e.g. "4 h 20 min", "45 min". */
    public static String duration(long minutes) {
        if (minutes < 60) return minutes + " min";
        long h = minutes / 60, m = minutes % 60;
        return h + " h" + (m > 0 ? " " + m + " min" : "");
    }
}
