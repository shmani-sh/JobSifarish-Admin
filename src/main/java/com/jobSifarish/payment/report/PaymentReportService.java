package com.jobSifarish.payment.report;

import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.report.dto.AmountCount;
import com.jobSifarish.payment.report.dto.CurrentMoneyDTO;
import com.jobSifarish.payment.report.dto.EarningsTrendDTO;
import com.jobSifarish.payment.report.dto.LearnerSpendRowDTO;
import com.jobSifarish.payment.report.dto.MentorEarningsRowDTO;
import com.jobSifarish.payment.report.dto.PaymentSummaryReportDTO;
import com.jobSifarish.payment.report.dto.PeriodInfo;
import com.jobSifarish.payment.report.dto.PersonPaymentReportDTO;
import com.jobSifarish.specification.PaymentSpecifications;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;

/**
 * Read-only payment reports for the admin panel: totals for a period, totals per day/week/month/year, per
 * mentor, per learner, and one mentor's or learner's summary. Every report can be narrowed to payments with
 * certain outcomes (cancelled, refunded...). Nothing here changes data.
 */
@Service
@RequiredArgsConstructor
public class PaymentReportService {

    /** Most chart points one request may ask for (a bit over a year of days). */

    private final PaymentDAO paymentDAO;
    private final UserDAO userDAO;


    /** Whose payments: one mentor, one learner, or everyone (null). */
    public record Person(String role, UserDO user) {

        Specification<PaymentDO> spec() {
            return "MENTOR".equals(role)
                    ? PaymentSpecifications.mentor(user.getUserId())
                    : PaymentSpecifications.learner(user.getUserId());
        }
    }

    // ---------------------------------------------------------------- period totals

    @Transactional(readOnly = true)
    public PaymentSummaryReportDTO summary(ReportPeriod period, Set<PaymentOutcome> outcomes) {
        Totals t = totals(period, null, outcomes);
        return new PaymentSummaryReportDTO(PeriodInfo.of(period), names(outcomes), t.money.toDTO(), t.byOutcome());
    }

    /** Totals of the period plus, for the payments made in it, how many have each outcome. */
    private Totals totals(ReportPeriod period, Specification<PaymentDO> who, Set<PaymentOutcome> outcomes) {
        Totals t = new Totals();
        for (PaymentDO p : rows(period.fromMillis(), period.toMillis(), who, outcomes)) {
            PeriodTotals.distribute(p, at -> period.contains(at) ? t.money : null);
            if (period.contains(p.getPaymentTime())) {
                for (PaymentOutcome o : PaymentOutcome.of(p)) {
                    t.add(o, p.getPaymentAmount());
                }
            }
        }
        return t;
    }

    private static final class Totals {
        final PeriodTotals money = new PeriodTotals();
        final EnumMap<PaymentOutcome, long[]> counts = new EnumMap<>(PaymentOutcome.class);
        final EnumMap<PaymentOutcome, double[]> amounts = new EnumMap<>(PaymentOutcome.class);

        void add(PaymentOutcome o, double amount) {
            counts.computeIfAbsent(o, k -> new long[1])[0]++;
            amounts.computeIfAbsent(o, k -> new double[1])[0] += amount;
        }

        Map<String, AmountCount> byOutcome() {
            Map<String, AmountCount> map = new LinkedHashMap<>();
            for (PaymentOutcome o : PaymentOutcome.values()) {
                long c = counts.containsKey(o) ? counts.get(o)[0] : 0;
                double a = amounts.containsKey(o) ? amounts.get(o)[0] : 0.0;
                map.put(o.name(), new AmountCount(c, Money.round(a)));
            }
            return map;
        }
    }

    private List<PaymentDO> rows(long from, long to, Specification<PaymentDO> who, Set<PaymentOutcome> outcomes) {
        return paymentDAO.findAll(Specification.allOf(PaymentSpecifications.touchedBetween(from, to), who,
                PaymentSpecifications.outcomes(outcomes)));
    }

    // ---------------------------------------------------------------- chart

    @Transactional(readOnly = true)
    public EarningsTrendDTO trend(ReportPeriod period, String groupBy, Set<PaymentOutcome> outcomes) {
        return trend(period, groupBy, outcomes, null);
    }

    @Transactional(readOnly = true)
    public EarningsTrendDTO trend(ReportPeriod period, String groupBy, Set<PaymentOutcome> outcomes, Person person) {
        TimeBuckets.GroupBy group = TimeBuckets.parse(groupBy);
        long from = period.isAllTime() ? ReportPeriod.startOf(firstPaymentDay(period.toDate())) : period.fromMillis();
        long to = period.toMillis();
        List<TimeBuckets.Bucket> ranges = TimeBuckets.of(group, from, to);

        List<PeriodTotals> totals = new ArrayList<>(ranges.size());
        for (int i = 0; i < ranges.size(); i++) totals.add(new PeriodTotals());
        for (PaymentDO p : rows(from, to, person == null ? null : person.spec(), outcomes)) {
            PeriodTotals.distribute(p, at -> {
                int i = TimeBuckets.indexOf(ranges, at);
                return i < 0 ? null : totals.get(i);
            });
        }

        PeriodTotals total = new PeriodTotals();
        List<EarningsTrendDTO.Bucket> buckets = new ArrayList<>(ranges.size());
        for (int i = 0; i < ranges.size(); i++) {
            TimeBuckets.Bucket r = ranges.get(i);
            total.add(totals.get(i));
            buckets.add(new EarningsTrendDTO.Bucket(r.label(), r.from(), r.to(), totals.get(i).toDTO()));
        }
        PeriodInfo info = period.isAllTime() && !ranges.isEmpty()
                ? new PeriodInfo(period.name(), ranges.get(0).from(), ranges.get(ranges.size() - 1).to())
                : PeriodInfo.of(period);
        String userId = person == null ? null : HashIdUtil.encode(person.user().getUserId());
        return new EarningsTrendDTO(info, group.name(), names(outcomes), userId, buckets, total.toDTO());
    }

    private LocalDate firstPaymentDay(LocalDate fallback) {
        Long first = paymentDAO.findFirstPaymentTime();
        return first == null ? fallback : Instant.ofEpochMilli(first).atZone(ReportPeriod.IST).toLocalDate();
    }

    // ---------------------------------------------------------------- per mentor / per learner

    @Transactional(readOnly = true)
    public Page<MentorEarningsRowDTO> mentors(ReportPeriod period, Set<PaymentOutcome> outcomes, String query, String sortBy,
                                              int pageNo, int noOfRecords) {
        Pageable pageable = Paging.of(pageNo, noOfRecords, 20, null);
        Comparator<MentorEarningsRowDTO> order = mentorOrder(sortBy);
        Map<Long, UserDO> users = new LinkedHashMap<>();
        Map<Long, PeriodTotals> totals = new HashMap<>();
        for (PaymentDO p : rows(period.fromMillis(), period.toMillis(), null, outcomes)) {
            UserDO mentor = p.getPaymentReceivedUserDO();
            if (mentor == null || mentor.getUserId() == null) continue;
            users.putIfAbsent(mentor.getUserId(), mentor);
            PeriodTotals t = totals.computeIfAbsent(mentor.getUserId(), id -> new PeriodTotals());
            PeriodTotals.distribute(p, at -> period.contains(at) ? t : null);
        }
        Map<Long, CurrentMoney> now = currentByUser(true, outcomes);

        List<MentorEarningsRowDTO> rows = new ArrayList<>();
        for (UserDO u : users.values()) {
            if (!matches(u, query)) continue;
            PeriodTotals t = totals.get(u.getUserId());
            if (t.isEmpty()) continue;
            CurrentMoney c = now.getOrDefault(u.getUserId(), new CurrentMoney());
            rows.add(new MentorEarningsRowDTO(HashIdUtil.encode(u.getUserId()), u.getFullName(), u.getEmailAddress(),
                    t.receivedCount(), t.received(), t.refunded(), t.commission(), t.fees(), t.penalties(),
                    t.payouts(), t.payoutCount(), Money.round(c.awaiting), Money.round(c.held),
                    u.getPendingDuesAmount() != null ? Money.round(u.getPendingDuesAmount()) : 0.0));
        }
        rows.sort(order);
        return page(rows, pageable);
    }

    private static Comparator<MentorEarningsRowDTO> mentorOrder(String sortBy) {
        String key = sortBy == null || sortBy.isBlank() ? "LEARNERS_PAID" : sortBy.trim().toUpperCase(Locale.ROOT);
        Comparator<MentorEarningsRowDTO> byName = Comparator.comparing(r -> r.name() == null ? "" : r.name().toLowerCase(Locale.ROOT));
        return switch (key) {
            case "LEARNERS_PAID" -> Comparator.comparingDouble(MentorEarningsRowDTO::learnersPaid).reversed().thenComparing(byName);
            case "PAID_TO_MENTOR" -> Comparator.comparingDouble(MentorEarningsRowDTO::paidToMentor).reversed().thenComparing(byName);
            case "COMMISSION" -> Comparator.comparingDouble(MentorEarningsRowDTO::commissionEarned).reversed().thenComparing(byName);
            case "REFUNDED" -> Comparator.comparingDouble(MentorEarningsRowDTO::refunded).reversed().thenComparing(byName);
            case "AWAITING_PAYOUT" -> Comparator.comparingDouble(MentorEarningsRowDTO::awaitingPayoutNow).reversed().thenComparing(byName);
            case "SESSIONS" -> Comparator.comparingLong(MentorEarningsRowDTO::paidSessions).reversed().thenComparing(byName);
            case "NAME" -> byName;
            default -> throw BusinessException.badRequest("Invalid sortBy '" + sortBy
                    + "'. Allowed: LEARNERS_PAID, PAID_TO_MENTOR, COMMISSION, REFUNDED, AWAITING_PAYOUT, SESSIONS, NAME");
        };
    }

    @Transactional(readOnly = true)
    public Page<LearnerSpendRowDTO> learners(ReportPeriod period, Set<PaymentOutcome> outcomes, String query, String sortBy,
                                             int pageNo, int noOfRecords) {
        Pageable pageable = Paging.of(pageNo, noOfRecords, 20, null);
        Comparator<LearnerSpendRowDTO> order = learnerOrder(sortBy);
        Map<Long, UserDO> users = new LinkedHashMap<>();
        Map<Long, PeriodTotals> totals = new HashMap<>();
        Map<Long, Long> cancellations = new HashMap<>();
        for (PaymentDO p : rows(period.fromMillis(), period.toMillis(), null, outcomes)) {
            UserDO learner = p.getPaymentByUserDO();
            if (learner == null || learner.getUserId() == null) continue;
            users.putIfAbsent(learner.getUserId(), learner);
            PeriodTotals t = totals.computeIfAbsent(learner.getUserId(), id -> new PeriodTotals());
            PeriodTotals.distribute(p, at -> period.contains(at) ? t : null);
            if (period.contains(p.getPaymentTime()) && PaymentOutcome.of(p).contains(PaymentOutcome.CANCELLED_BY_LEARNER)) {
                cancellations.merge(learner.getUserId(), 1L, Long::sum);
            }
        }
        Map<Long, CurrentMoney> now = currentByUser(false, outcomes);

        List<LearnerSpendRowDTO> rows = new ArrayList<>();
        for (UserDO u : users.values()) {
            if (!matches(u, query)) continue;
            PeriodTotals t = totals.get(u.getUserId());
            if (t.receivedCount() == 0 && t.refundedCount() == 0) continue; // only payout events for this user
            CurrentMoney c = now.getOrDefault(u.getUserId(), new CurrentMoney());
            rows.add(new LearnerSpendRowDTO(HashIdUtil.encode(u.getUserId()), u.getFullName(), u.getEmailAddress(),
                    t.receivedCount(), t.received(), t.refundedCount(), t.refunded(),
                    Money.round(t.received() - t.refunded()), cancellations.getOrDefault(u.getUserId(), 0L),
                    Money.round(c.held)));
        }
        rows.sort(order);
        return page(rows, pageable);
    }

    private static Comparator<LearnerSpendRowDTO> learnerOrder(String sortBy) {
        String key = sortBy == null || sortBy.isBlank() ? "PAID" : sortBy.trim().toUpperCase(Locale.ROOT);
        Comparator<LearnerSpendRowDTO> byName = Comparator.comparing(r -> r.name() == null ? "" : r.name().toLowerCase(Locale.ROOT));
        return switch (key) {
            case "PAID" -> Comparator.comparingDouble(LearnerSpendRowDTO::paid).reversed().thenComparing(byName);
            case "REFUNDED" -> Comparator.comparingDouble(LearnerSpendRowDTO::refunded).reversed().thenComparing(byName);
            case "NET_SPENT" -> Comparator.comparingDouble(LearnerSpendRowDTO::netSpent).reversed().thenComparing(byName);
            case "PAYMENTS" -> Comparator.comparingLong(LearnerSpendRowDTO::payments).reversed().thenComparing(byName);
            case "CANCELLATIONS" -> Comparator.comparingLong(LearnerSpendRowDTO::cancelledByLearner).reversed().thenComparing(byName);
            case "NAME" -> byName;
            default -> throw BusinessException.badRequest("Invalid sortBy '" + sortBy
                    + "'. Allowed: PAID, REFUNDED, NET_SPENT, PAYMENTS, CANCELLATIONS, NAME");
        };
    }

    // ---------------------------------------------------------------- one mentor / one learner

    /** Loads the user from the path (404 when unknown) as the mentor or learner of the following report. */
    @Transactional(readOnly = true)
    public Person person(String role, String identifier) {
        Long id = userIdOf(identifier, "MENTOR".equals(role) ? "mentorUserId" : "learnerUserId");
        UserDO user = userDAO.findById(id).orElseThrow(() -> BusinessException.notFound("User not found: " + identifier));
        return new Person(role, user);
    }

    @Transactional(readOnly = true)
    public PersonPaymentReportDTO personSummary(Person person, ReportPeriod period, Set<PaymentOutcome> outcomes) {
        UserDO user = person.user();
        Totals t = totals(period, person.spec(), outcomes);
        Double dues = "MENTOR".equals(person.role())
                ? (user.getPendingDuesAmount() != null ? Money.round(user.getPendingDuesAmount()) : 0.0)
                : null;
        return new PersonPaymentReportDTO(person.role(), HashIdUtil.encode(user.getUserId()), user.getFullName(),
                user.getEmailAddress(), PeriodInfo.of(period), names(outcomes), t.money.toDTO(), t.byOutcome(),
                current(person.spec(), outcomes).toDTO(), dues);
    }

    /** A user id from a request: the encoded id the admin API returns, or the plain number. Null stays null. */
    public static Long userIdOf(String identifier, String parameter) {
        if (identifier == null || identifier.isBlank()) return null;
        Long id = HashIdUtil.decodeOrParse(identifier.trim());
        if (id == null) {
            throw BusinessException.badRequest("Invalid " + parameter + " '" + identifier + "'");
        }
        return id;
    }

    // ---------------------------------------------------------------- money waiting now

    private CurrentMoney current(Specification<PaymentDO> who, Set<PaymentOutcome> outcomes) {
        CurrentMoney c = new CurrentMoney();
        for (PaymentDO p : paymentDAO.findAll(Specification.allOf(PaymentSpecifications.moneyWaiting(), who,
                PaymentSpecifications.outcomes(outcomes)))) {
            c.add(p);
        }
        return c;
    }

    private Map<Long, CurrentMoney> currentByUser(boolean byMentor, Set<PaymentOutcome> outcomes) {
        Map<Long, CurrentMoney> map = new HashMap<>();
        for (PaymentDO p : paymentDAO.findAll(Specification.allOf(PaymentSpecifications.moneyWaiting(),
                PaymentSpecifications.outcomes(outcomes)))) {
            UserDO u = byMentor ? p.getPaymentReceivedUserDO() : p.getPaymentByUserDO();
            if (u == null || u.getUserId() == null) continue;
            map.computeIfAbsent(u.getUserId(), id -> new CurrentMoney()).add(p);
        }
        return map;
    }

    /** Money with the platform right now, by stage. */
    static final class CurrentMoney {
        long heldCount, awaitingCount, disputedCount, refundCount;
        double held, awaiting, disputed, refunds;

        void add(PaymentDO p) {
            if (!PaymentFigures.isPaid(p)) return; // order created but never paid
            switch (EscrowStatus.fromDb(p.getPaymentReceivingStatus())) {
                case HELD_IN_ESCROW -> { heldCount++; held += PaymentFigures.gross(p); }
                case PAYOUT_HOLD, CANCEL_COMPENSATION_PROCESSING, PAYOUT_INITIATED, PAYOUT_FAILED, PAYOUT_REVERSED -> {
                    awaitingCount++;
                    awaiting += PaymentFigures.net(p);
                }
                case DISPUTED_ON_HOLD -> { disputedCount++; disputed += PaymentFigures.gross(p); }
                case REFUND_PENDING, REFUND_FAILED -> { refundCount++; refunds += PaymentFigures.refundAmount(p); }
                default -> { }
            }
        }

        CurrentMoneyDTO toDTO() {
            return new CurrentMoneyDTO(
                    new AmountCount(heldCount, Money.round(held)),
                    new AmountCount(awaitingCount, Money.round(awaiting)),
                    new AmountCount(disputedCount, Money.round(disputed)),
                    new AmountCount(refundCount, Money.round(refunds)));
        }
    }

    // ---------------------------------------------------------------- helpers

    private static List<String> names(Set<PaymentOutcome> outcomes) {
        return outcomes == null ? List.of() : outcomes.stream().sorted().map(Enum::name).toList();
    }

    private static boolean matches(UserDO u, String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return (u.getFullName() != null && u.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (u.getEmailAddress() != null && u.getEmailAddress().toLowerCase(Locale.ROOT).contains(q));
    }

    private static <T> Page<T> page(List<T> all, Pageable pageable) {
        int from = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }
}
