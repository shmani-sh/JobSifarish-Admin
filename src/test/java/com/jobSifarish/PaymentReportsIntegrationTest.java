package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.enums.PaymentPurpose;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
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
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Payment reports end to end on H2, with payments in March 2021 so other tests' data (dated today) never
 * falls into the report period.
 *
 * <pre>
 *  P1  1 Mar  paid 1000 (gateway charge 23.60) -> released to mentor 5 Mar: mentor 900, commission 100
 *  P2  2 Mar  paid 500  -> mentor cancelled, full refund 3 Mar, mentor penalty 50
 *  P3 10 Mar  paid 800  -> learner cancelled: refund 400 on 11 Mar, fee kept 80, mentor compensation 320 waiting
 *  P4  4 Mar  order created, never paid (ignored)
 *  P5 15 Mar  paid 600  -> session still to come (held)
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentReportsIntegrationTest {

    private static final String PASS = "Str0ng!Passw0rd";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;
    @Autowired UserDAO userDAO;
    @Autowired PaymentDAO paymentDAO;

    private UserDO mentor;
    private UserDO learner;

    @BeforeEach
    void setup() {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        staff("rpt.finance@test.local", AdminRole.FINANCE);
        staff("rpt.ops@test.local", AdminRole.OPERATIONS);
        mentor = user("rpt.mentor@test.local", "Report Mentor", true);
        learner = user("rpt.learner@test.local", "Report Learner", false);
        if (paymentDAO.findAll().stream().noneMatch(p -> "order_rpt_1".equals(p.getOrderId()))) {
            seedPayments();
        }
    }

    private void seedPayments() {
        PaymentDO p1 = payment("order_rpt_1", at(1, 10), 1000.0, "SUCCESS", "DISBURSED");
        p1.setLearnerGatewayCharge(23.60);
        p1.setPlatformCommissionAmount(100.0);
        p1.setNetPayoutAmount(900.0);
        p1.setDisbursedAt(at(5, 12));
        p1.setPayoutTransactionId("UTR-RPT-001");
        p1.setPayoutMethod("BANK_TRANSFER");
        p1.setPayoutApprovedBy("rpt.finance@test.local");
        paymentDAO.save(p1);

        PaymentDO p2 = payment("order_rpt_2", at(2, 9), 500.0, "REFUNDED", "REFUNDED_TO_LEARNER");
        p2.setCancelledByRole("MENTOR");
        p2.setPlatformCancellationFee(50.0);
        p2.setRefundAmount(500.0);
        p2.setRefundStatus("PROCESSED");
        p2.setRefundInitiatedAt(at(2, 18));
        p2.setRefundCompletedAt(at(3, 11));
        paymentDAO.save(p2);

        PaymentDO p3 = payment("order_rpt_3", at(10, 15), 800.0, "SUCCESS", "CANCEL_COMPENSATION_PROCESSING");
        p3.setCancelledByRole("LEARNER");
        p3.setPlatformCancellationFee(80.0);
        p3.setMentorCompensationAmount(320.0);
        p3.setNetPayoutAmount(320.0);
        p3.setRefundAmount(400.0);
        p3.setRefundStatus("PROCESSED");
        p3.setRefundCompletedAt(at(11, 10));
        paymentDAO.save(p3);

        paymentDAO.save(payment("order_rpt_4", at(4, 10), 700.0, "PENDING", "PENDING"));
        paymentDAO.save(payment("order_rpt_5", at(15, 20), 600.0, "SUCCESS", "HELD_IN_ESCROW"));
    }

    private static long at(int dayOfMarch2021, int hour) {
        return LocalDateTime.of(2021, 3, dayOfMarch2021, hour, 0).atZone(IST).toInstant().toEpochMilli();
    }

    private PaymentDO payment(String orderId, long paidAt, double amount, String paymentStatus, String escrow) {
        PaymentDO p = new PaymentDO();
        p.setPaymentByUserDO(learner);
        p.setPaymentReceivedUserDO(mentor);
        p.setPaymentAmount(amount);
        p.setSessionBaseAmount(amount);
        p.setPaymentStatus(paymentStatus);
        p.setPaymentReceivingStatus(escrow);
        p.setPaymentGateway("CASHFREE");
        p.setOrderId(orderId);
        p.setTransactionId("cf_" + orderId);
        p.setPaymentPurpose(PaymentPurpose.LIVE_SESSION);
        p.setPaymentTime(paidAt);
        return p;
    }

    private void staff(String email, AdminRole role) {
        if (adminUserDAO.findByEmailAddressIgnoreCase(email).isPresent()) return;
        adminUserDAO.save(AdminUserModel.builder().emailAddress(email).fullName(role.name())
                .password(encoder.encode(PASS)).role(role).employmentStatus("ACTIVE").isActive(true)
                .isUserBlocked(false).isDeleted(false).createdAt(System.currentTimeMillis()).build());
    }

    private UserDO user(String email, String name, boolean isMentor) {
        UserDO existing = userDAO.findByEmailAddress(email);
        if (existing != null) return existing;
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName(name);
        u.setPassword(encoder.encode(PASS));
        u.setUserRole(Role.USER);
        u.setEmailVerified(true);
        u.setMentorVerified(isMentor);
        u.setAvailableForSession(isMentor);
        u.setPendingDuesAmount(isMentor ? 50.0 : 0.0);
        return userDAO.save(u);
    }

    private String jwt(String email) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + email + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();
    }

    private JsonNode getData(String token, String url) throws Exception {
        MvcResult res = mvc.perform(get(url).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data");
    }

    private static final String MARCH = "from=2021-03-01&to=2021-03-31";

    @Test
    void summary_countsEachEventOnItsOwnDay() throws Exception {
        JsonNode t = getData(jwt("rpt.finance@test.local"), "/api/admin/payment/reports/summary?" + MARCH).path("totals");

        assertThat(t.path("received").path("count").asLong()).isEqualTo(4);          // P4 never paid
        assertThat(t.path("received").path("amount").asDouble()).isEqualTo(2900.0);
        assertThat(t.path("refunded").path("count").asLong()).isEqualTo(2);
        assertThat(t.path("refunded").path("amount").asDouble()).isEqualTo(900.0);
        assertThat(t.path("netReceived").asDouble()).isEqualTo(2000.0);
        assertThat(t.path("paidToMentors").path("amount").asDouble()).isEqualTo(900.0);
        assertThat(t.path("commissionEarned").path("amount").asDouble()).isEqualTo(100.0);
        assertThat(t.path("cancellationFeesKept").path("amount").asDouble()).isEqualTo(80.0);
        assertThat(t.path("mentorPenalties").path("amount").asDouble()).isEqualTo(50.0);
        assertThat(t.path("platformEarnings").asDouble()).isEqualTo(230.0);
        assertThat(t.path("gatewayFeesCollected").asDouble()).isEqualTo(23.6);
    }

    @Test
    void summary_forThreeDays_leavesOutThePayoutOnTheFifth() throws Exception {
        String token = jwt("rpt.finance@test.local");
        JsonNode t = getData(token, "/api/admin/payment/reports/summary?from=2021-03-01&to=2021-03-03").path("totals");
        assertThat(t.path("received").path("amount").asDouble()).isEqualTo(1500.0);
        assertThat(t.path("refunded").path("amount").asDouble()).isEqualTo(500.0);
        assertThat(t.path("paidToMentors").path("count").asLong()).isZero();
        assertThat(t.path("commissionEarned").path("amount").asDouble()).isZero();

        // the overview keeps its all-time figures and adds the period on request
        JsonNode overview = getData(token, "/api/admin/payment/overview?from=2021-03-01&to=2021-03-03");
        assertThat(overview.has("totalGrossVolume")).isTrue();
        assertThat(overview.path("periodSummary").path("totals").path("received").path("amount").asDouble()).isEqualTo(1500.0);
        assertThat(getData(token, "/api/admin/payment/overview").has("periodSummary")).isFalse();
    }

    @Test
    void earnings_byWeek_putsEachEventInItsWeek() throws Exception {
        JsonNode data = getData(jwt("rpt.finance@test.local"),
                "/api/admin/payment/reports/earnings?from=2021-03-01&to=2021-03-21&groupBy=WEEK");
        JsonNode buckets = data.path("buckets");
        assertThat(buckets.size()).isEqualTo(3); // 1-7, 8-14, 15-21 March (1 March 2021 was a Monday)
        assertThat(buckets.get(0).path("from").asText()).isEqualTo("2021-03-01");
        assertThat(buckets.get(0).path("to").asText()).isEqualTo("2021-03-07");
        assertThat(buckets.get(0).path("totals").path("received").path("amount").asDouble()).isEqualTo(1500.0);
        assertThat(buckets.get(0).path("totals").path("paidToMentors").path("amount").asDouble()).isEqualTo(900.0);
        assertThat(buckets.get(1).path("totals").path("received").path("amount").asDouble()).isEqualTo(800.0);
        assertThat(buckets.get(1).path("totals").path("refunded").path("amount").asDouble()).isEqualTo(400.0);
        assertThat(buckets.get(2).path("totals").path("received").path("amount").asDouble()).isEqualTo(600.0);
        assertThat(data.path("total").path("received").path("amount").asDouble()).isEqualTo(2900.0);

        JsonNode byDay = getData(jwt("rpt.finance@test.local"), "/api/admin/payment/reports/earnings?" + MARCH);
        assertThat(byDay.path("groupBy").asText()).isEqualTo("DAY");
        assertThat(byDay.path("buckets").size()).isEqualTo(31); // empty days included
    }

    @Test
    void mentorAndLearnerReports_andOnePersonSummaries() throws Exception {
        String token = jwt("rpt.finance@test.local");
        String mentorId = HashIdUtil.encode(mentor.getUserId());
        String learnerId = HashIdUtil.encode(learner.getUserId());

        JsonNode mentors = getData(token, "/api/admin/payment/reports/mentors?" + MARCH + "&query=rpt.mentor@");
        assertThat(mentors.size()).isEqualTo(1);
        JsonNode m = mentors.get(0);
        assertThat(m.path("mentorUserId").asText()).isEqualTo(mentorId);
        assertThat(m.path("paidSessions").asLong()).isEqualTo(4);
        assertThat(m.path("learnersPaid").asDouble()).isEqualTo(2900.0);
        assertThat(m.path("paidToMentor").asDouble()).isEqualTo(900.0);
        assertThat(m.path("commissionEarned").asDouble()).isEqualTo(100.0);
        assertThat(m.path("awaitingPayoutNow").asDouble()).isEqualTo(320.0);
        assertThat(m.path("heldForUpcomingSessionsNow").asDouble()).isEqualTo(600.0);
        assertThat(m.path("pendingDuesNow").asDouble()).isEqualTo(50.0);

        JsonNode learners = getData(token, "/api/admin/payment/reports/learners?" + MARCH + "&query=rpt.learner@");
        assertThat(learners.size()).isEqualTo(1);
        JsonNode l = learners.get(0);
        assertThat(l.path("paid").asDouble()).isEqualTo(2900.0);
        assertThat(l.path("refunded").asDouble()).isEqualTo(900.0);
        assertThat(l.path("netSpent").asDouble()).isEqualTo(2000.0);
        assertThat(l.path("cancelledByLearner").asLong()).isEqualTo(1);

        JsonNode one = getData(token, "/api/admin/payment/reports/mentors/" + mentorId + "?" + MARCH);
        assertThat(one.path("role").asText()).isEqualTo("MENTOR");
        assertThat(one.path("totals").path("received").path("amount").asDouble()).isEqualTo(2900.0);
        assertThat(one.path("now").path("awaitingPayout").path("amount").asDouble()).isEqualTo(320.0);
        assertThat(one.path("now").path("heldForUpcomingSessions").path("amount").asDouble()).isEqualTo(600.0);
        assertThat(one.path("pendingDuesNow").asDouble()).isEqualTo(50.0);

        JsonNode oneLearner = getData(token, "/api/admin/payment/reports/learners/" + learnerId + "?" + MARCH);
        assertThat(oneLearner.path("role").asText()).isEqualTo("LEARNER");
        assertThat(oneLearner.path("totals").path("refunded").path("amount").asDouble()).isEqualTo(900.0);

        // their payments: the transactions list filtered by mentor and date (newest first)
        JsonNode list = getData(token, "/api/admin/payment/transactions?mentorUserId=" + mentorId + "&from=2021-03-01&to=2021-03-02");
        assertThat(list.size()).isEqualTo(2);
        assertThat(list.get(0).path("orderId").asText()).isEqualTo("order_rpt_2");
        assertThat(list.get(1).path("orderId").asText()).isEqualTo("order_rpt_1");
        assertThat(getData(token, "/api/admin/payment/transactions?learnerUserId=" + learnerId + "&period=ALL&gateway=cashfree").size())
                .isGreaterThanOrEqualTo(5);
    }

    @Test
    void csvDownloads_haveTheRowsAndAreAudited() throws Exception {
        String token = jwt("rpt.finance@test.local");
        String mentorId = HashIdUtil.encode(mentor.getUserId());
        long auditsBefore = auditLogDAO.count();

        MvcResult payouts = mvc.perform(get("/api/admin/payment/export/payouts.csv?" + MARCH + "&mentorUserId=" + mentorId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("jobsifarish-payouts_2021-03-01_to_2021-03-31.csv")))
                .andReturn();
        String payoutCsv = new String(payouts.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        String[] payoutLines = payoutCsv.split("\r\n");
        assertThat(payoutLines).hasSize(2); // header + P1
        assertThat(payoutLines[1]).contains("900.00", "UTR-RPT-001", "Report Mentor", "2021-03-05 12:00");

        MvcResult payments = mvc.perform(get("/api/admin/payment/export/transactions.csv?" + MARCH + "&mentorUserId=" + mentorId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        String paymentCsv = new String(payments.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(paymentCsv).startsWith("\uFEFFPayment ID,");
        assertThat(paymentCsv.split("\r\n")).hasSize(6); // header + 5 rows (the unpaid order is listed with its status)
        assertThat(paymentCsv).contains("order_rpt_3", "LEARNER", "80.00");

        assertThat(auditLogDAO.count()).isEqualTo(auditsBefore + 2);
    }

    @Test
    void outcomeFilter_narrowsEveryTotal() throws Exception {
        String token = jwt("rpt.finance@test.local");
        JsonNode learnerCancel = getData(token, "/api/admin/payment/reports/summary?" + MARCH + "&outcome=CANCELLED_BY_LEARNER");
        assertThat(learnerCancel.path("outcomes").get(0).asText()).isEqualTo("CANCELLED_BY_LEARNER");
        JsonNode t = learnerCancel.path("totals");
        assertThat(t.path("received").path("amount").asDouble()).isEqualTo(800.0);
        assertThat(t.path("refunded").path("amount").asDouble()).isEqualTo(400.0);
        assertThat(t.path("cancellationFeesKept").path("amount").asDouble()).isEqualTo(80.0);
        assertThat(t.path("mentorPenalties").path("amount").asDouble()).isZero();

        JsonNode refunded = getData(token, "/api/admin/payment/reports/summary?" + MARCH + "&outcome=REFUNDED").path("totals");
        assertThat(refunded.path("received").path("amount").asDouble()).isEqualTo(1300.0); // P2 + P3
        assertThat(refunded.path("refunded").path("amount").asDouble()).isEqualTo(900.0);
        assertThat(refunded.path("paidToMentors").path("count").asLong()).isZero();

        // two outcomes = either one (comma-separated or repeated)
        JsonNode cancelled = getData(token, "/api/admin/payment/reports/summary?" + MARCH
                + "&outcome=CANCELLED_BY_LEARNER&outcome=CANCELLED_BY_MENTOR").path("totals");
        assertThat(cancelled.path("received").path("count").asLong()).isEqualTo(2);
        assertThat(cancelled.path("platformEarnings").asDouble()).isEqualTo(130.0); // fee 80 + penalty 50
    }

    @Test
    void byOutcome_breaksDownThePaymentsOfThePeriod_andMatchesTheListFilter() throws Exception {
        String token = jwt("rpt.finance@test.local");
        String mentorId = HashIdUtil.encode(mentor.getUserId());
        JsonNode by = getData(token, "/api/admin/payment/reports/mentors/" + mentorId + "?" + MARCH).path("byOutcome");
        assertThat(by.path("PAID_OUT").path("amount").asDouble()).isEqualTo(1000.0);
        assertThat(by.path("AWAITING_PAYOUT").path("amount").asDouble()).isEqualTo(800.0);
        assertThat(by.path("UPCOMING").path("amount").asDouble()).isEqualTo(600.0);
        assertThat(by.path("CANCELLED_BY_LEARNER").path("count").asLong()).isEqualTo(1);
        assertThat(by.path("CANCELLED_BY_MENTOR").path("amount").asDouble()).isEqualTo(500.0);
        assertThat(by.path("REFUNDED").path("count").asLong()).isEqualTo(2);
        assertThat(by.path("REFUND_IN_PROGRESS").path("count").asLong()).isZero();
        assertThat(by.path("DISPUTED").path("count").asLong()).isZero();
        assertThat(by.path("UNPAID").path("amount").asDouble()).isEqualTo(700.0);

        // the database filter of the payments list gives the same counts for every outcome
        for (var outcome : com.jobSifarish.payment.report.PaymentOutcome.values()) {
            JsonNode list = getData(token, "/api/admin/payment/reports/mentors/" + mentorId + "/transactions?" + MARCH
                    + "&outcome=" + outcome.name() + "&noOfRecords=100");
            assertThat(list.size()).as(outcome.name()).isEqualTo(by.path(outcome.name()).path("count").asInt());
        }
    }

    @Test
    void onePerson_endpoints_withPathIds() throws Exception {
        String token = jwt("rpt.finance@test.local");
        String mentorId = HashIdUtil.encode(mentor.getUserId());
        String learnerId = HashIdUtil.encode(learner.getUserId());

        JsonNode chart = getData(token, "/api/admin/payment/reports/mentors/" + mentorId + "/earnings?" + MARCH + "&groupBy=MONTH");
        assertThat(chart.path("userId").asText()).isEqualTo(mentorId);
        assertThat(chart.path("buckets").size()).isEqualTo(1);
        assertThat(chart.path("buckets").get(0).path("label").asText()).isEqualTo("2021-03");
        assertThat(chart.path("total").path("received").path("amount").asDouble()).isEqualTo(2900.0);

        JsonNode byYear = getData(token, "/api/admin/payment/reports/learners/" + learnerId
                + "/earnings?from=2020-06-01&to=2021-12-31&groupBy=YEAR");
        assertThat(byYear.path("buckets").size()).isEqualTo(2);
        assertThat(byYear.path("buckets").get(1).path("label").asText()).isEqualTo("2021");
        assertThat(byYear.path("buckets").get(1).path("totals").path("refunded").path("amount").asDouble()).isEqualTo(900.0);

        JsonNode cancelledPayments = getData(token, "/api/admin/payment/reports/learners/" + learnerId
                + "/transactions?outcome=CANCELLED_BY_LEARNER,CANCELLED_BY_MENTOR&" + MARCH);
        assertThat(cancelledPayments.size()).isEqualTo(2);

        MvcResult csv = mvc.perform(get("/api/admin/payment/reports/learners/" + learnerId
                        + "/export/transactions.csv?" + MARCH + "&outcome=CANCELLED_BY_LEARNER")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        String[] lines = new String(csv.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8).split("\r\n");
        assertThat(lines).hasSize(2);
        assertThat(lines[0]).endsWith(",Outcome");
        assertThat(lines[1]).contains("order_rpt_3").endsWith("Awaiting payout; Cancelled by learner; Refunded");

        MvcResult payouts = mvc.perform(get("/api/admin/payment/reports/mentors/" + mentorId + "/export/payouts.csv")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        assertThat(new String(payouts.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8).split("\r\n")).hasSize(2);

        mvc.perform(get("/api/admin/payment/reports/mentors/999999999/transactions").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/payment/reports/learners/" + learnerId + "?outcome=LOST").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void badInput_andOtherRoles_areRefused() throws Exception {
        String token = jwt("rpt.finance@test.local");
        mvc.perform(get("/api/admin/payment/reports/summary?period=FORTNIGHT").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/reports/summary?from=2021-03-10&to=2021-03-01").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/reports/earnings?groupBy=HOUR").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/reports/earnings?from=2020-01-01&to=2021-12-31&groupBy=DAY").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()); // more than 400 days
        mvc.perform(get("/api/admin/payment/reports/mentors?sortBy=RANDOM").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/transactions?mentorUserId=not-an-id").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        String ops = jwt("rpt.ops@test.local");
        mvc.perform(get("/api/admin/payment/reports/summary").header("Authorization", "Bearer " + ops))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/export/payouts.csv").header("Authorization", "Bearer " + ops))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/reports/summary")).andExpect(status().isUnauthorized());
    }
}
