package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PayoutAccountOtpDAO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.entity.PayoutAccountOtpDO;
import com.jobSifarish.payment.otp.PayoutAccountOtpService;
import com.jobSifarish.payment.service.AdminEmailAlertService;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Staff confirm a mentor's new payout account by phone with a one-time code. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PayoutAccountOtpIntegrationTest {

    private static final String PASS = "Str0ng!Passw0rd";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;
    @Autowired UserDAO userDAO;
    @Autowired MentorPayoutAccountDAO accountDAO;
    @Autowired PayoutAccountOtpDAO otpDAO;
    @Autowired PayoutAccountOtpService otpService;

    @MockBean AdminEmailAlertService email;

    private UserDO mentor;
    private String phone;
    private MentorPayoutAccountDO account;
    private String base;
    private String token;

    @BeforeEach
    void setup() throws Exception {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        staff("otp.finance@test.local", AdminRole.FINANCE);
        staff("otp.support@test.local", AdminRole.SUPPORT);
        when(email.canSend()).thenReturn(true);

        // a fresh mentor per test, so limits and codes never carry over
        String tag = UUID.randomUUID().toString().substring(0, 8);
        UserDO u = new UserDO();
        u.setEmailAddress("otp.mentor." + tag + "@test.local");
        u.setFullName("Otp Mentor");
        u.setMobileNumber(phone = "98" + String.format("%08d", (long) (Math.random() * 100_000_000L)));
        u.setPassword(encoder.encode(PASS));
        u.setUserRole(Role.USER);
        u.setEmailVerified(true);
        u.setMentorVerified(true);
        mentor = userDAO.save(u);
        account = accountDAO.save(newAccount("XXXX4321", "PENDING", System.currentTimeMillis() + 20 * 3_600_000L));
        base = "/api/admin/payment/mentor/" + HashIdUtil.encode(mentor.getUserId()) + "/payout-account/otp";
        token = jwt("otp.finance@test.local");
    }

    @AfterEach
    void restoreLimits() {
        ReflectionTestUtils.setField(otpService, "resendSeconds", 60L);
    }

    private MentorPayoutAccountDO newAccount(String masked, String status, Long allowedAfter) {
        return MentorPayoutAccountDO.builder()
                .user(mentor).accountHolderName("Otp Mentor").payoutMode("BANK_ACCOUNT")
                .maskedAccountNumber(masked).ifscCode("HDFC0001234")
                .verificationStatus(status).isPrimary(true).payoutsAllowedAfter(allowedAfter)
                .createdAt(System.currentTimeMillis()).updatedAt(System.currentTimeMillis())
                .build();
    }

    private void staff(String emailAddress, AdminRole role) {
        if (adminUserDAO.findByEmailAddressIgnoreCase(emailAddress).isPresent()) return;
        adminUserDAO.save(AdminUserModel.builder().emailAddress(emailAddress).fullName(role.name())
                .password(encoder.encode(PASS)).role(role).employmentStatus("ACTIVE").isActive(true)
                .isUserBlocked(false).isDeleted(false).createdAt(System.currentTimeMillis()).build());
    }

    private String jwt(String emailAddress) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + emailAddress + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();
    }

    private ResultActions sendCode(String comment) throws Exception {
        return mvc.perform(post(base).header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"" + comment + "\"}"));
    }

    private ResultActions enter(String otp) throws Exception {
        return mvc.perform(post(base + "/verify").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"otp\":\"" + otp + "\"}"));
    }

    /** The code e-mailed for the n-th send (1-based) in this test. */
    private String emailedCode(int sends) throws Exception {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(email, times(sends)).sendPayoutAccountOtpEmail(eq(mentor.getEmailAddress()), eq("Otp Mentor"),
                eq("XXXX4321"), code.capture(), eq(10L));
        return code.getValue();
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void rightCode_activatesTheAccountAtOnce_andIsAudited() throws Exception {
        long auditsBefore = auditLogDAO.count();
        sendCode("Mentor called support, wants payouts today")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.codeStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.triesLeft").value(3))
                .andExpect(jsonPath("$.data.accountId").value(account.getId()))
                .andExpect(jsonPath("$.data.account").value("XXXX4321"))
                .andExpect(jsonPath("$.data.mentorPhone").value(phone))
                .andExpect(jsonPath("$.data.sentTo").value(org.hamcrest.Matchers.startsWith("ot***@")));
        String code = emailedCode(1);
        assertThat(code).matches("\\d{6}");

        // only a hash is stored, and the status never shows the code
        PayoutAccountOtpDO stored = otpDAO.findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(mentor.getUserId()).orElseThrow();
        assertThat(stored.getCodeHash()).doesNotContain(code);
        String statusJson = mvc.perform(get(base).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(statusJson).doesNotContain(code);

        enter(code).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("VERIFIED"));

        MentorPayoutAccountDO after = accountDAO.findById(account.getId()).orElseThrow();
        assertThat(after.getVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(after.getPayoutsAllowedAfter()).isLessThanOrEqualTo(System.currentTimeMillis()); // active now
        assertThat(otpDAO.findById(stored.getId()).orElseThrow().getStatus()).isEqualTo("VERIFIED");
        assertThat(auditLogDAO.findAll()).anyMatch(a -> "PAYOUT_ACCOUNT_OTP_SENT".equals(a.getAction())
                && "Mentor called support, wants payouts today".equals(a.getRemarks()));
        assertThat(auditLogDAO.findAll()).anyMatch(a -> "PAYOUT_ACCOUNT_VERIFIED_BY_OTP".equals(a.getAction()));
        assertThat(auditLogDAO.count()).isGreaterThan(auditsBefore + 1);

        // the code cannot be used twice
        enter(code).andExpect(status().isBadRequest());
    }

    @Test
    void threeWrongTries_blockTheCode() throws Exception {
        sendCode("Confirming new bank account").andExpect(status().isOk());
        String bad = wrong(emailedCode(1));

        enter(bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Wrong code. 2 tries left."));
        enter("12ab").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Wrong code. 1 try left."));
        enter(bad).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("blocked")));

        mvc.perform(get(base).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.codeStatus").value("LOCKED"));
        enter(emailedCode(1)).andExpect(status().isBadRequest()); // even the right code is refused now
        assertThat(accountDAO.findById(account.getId()).orElseThrow().getVerificationStatus()).isEqualTo("PENDING");
    }

    @Test
    void sendingLimits_oneMinuteApart_andThreeCodesThenCooldown() throws Exception {
        sendCode("First code").andExpect(status().isOk());
        sendCode("Too soon").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("seconds")));

        ReflectionTestUtils.setField(otpService, "resendSeconds", 0L);
        sendCode("Second code").andExpect(status().isOk());
        sendCode("Third code").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.codesSentRecently").value(3))
                .andExpect(jsonPath("$.data.nextCodeAllowedAt").isNumber());
        sendCode("Fourth code").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("3 codes were already sent")));

        // a new code cancels the previous one: only the last code works
        List<PayoutAccountOtpDO> codes = otpDAO.findByMentorUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(mentor.getUserId(), 0L);
        assertThat(codes).extracting(PayoutAccountOtpDO::getStatus).containsExactly("REPLACED", "REPLACED", "ACTIVE");
        enter(emailedCode(3)).andExpect(status().isOk());
    }

    @Test
    void expiredCode_andChangedAccount_areRefused() throws Exception {
        sendCode("Confirming new bank account").andExpect(status().isOk());
        String code = emailedCode(1);
        PayoutAccountOtpDO otp = otpDAO.findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(mentor.getUserId()).orElseThrow();
        otp.setExpiresAt(System.currentTimeMillis() - 1);
        otpDAO.save(otp);
        enter(code).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This code has expired. Send a new code."));

        ReflectionTestUtils.setField(otpService, "resendSeconds", 0L);
        sendCode("Second try").andExpect(status().isOk());
        String second = emailedCode(2);
        // the mentor replaces the account after the code was sent
        account.setPrimary(false);
        accountDAO.save(account);
        accountDAO.save(newAccount("XXXX9999", "PENDING", System.currentTimeMillis() + 24 * 3_600_000L));
        enter(second).andExpect(status().isConflict());
        assertThat(otpDAO.findFirstByMentorUserIdOrderByCreatedAtDescIdDesc(mentor.getUserId()).orElseThrow().getStatus())
                .isEqualTo("REPLACED");
    }

    @Test
    void onlyPendingAccounts_mailProblems_andOtherRoles() throws Exception {
        // e-mail failure: 503, and it does not count as a sent code
        doThrow(new RuntimeException("SMTP down")).when(email)
                .sendPayoutAccountOtpEmail(anyString(), any(), any(), anyString(), anyLong());
        sendCode("Mail server test").andExpect(status().isServiceUnavailable());
        assertThat(otpDAO.findByMentorUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(mentor.getUserId(), 0L)).isEmpty();
        reset(email);
        when(email.canSend()).thenReturn(true);

        account.setVerificationStatus("VERIFIED");
        accountDAO.save(account);
        sendCode("Already active").andExpect(status().isConflict());

        sendCode("x").andExpect(status().isBadRequest()); // comment too short

        String support = jwt("otp.support@test.local");
        mvc.perform(post(base).header("Authorization", "Bearer " + support).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Support trying\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/mentor/999999999/payout-account/otp").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
