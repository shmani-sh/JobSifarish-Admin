package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.audit.AdminAuditLogDO;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.contact.dao.ContactUsDAO;
import com.jobSifarish.contact.dao.ContactUsReplyDAO;
import com.jobSifarish.contact.entity.ContactUsDO;
import com.jobSifarish.contact.entity.ContactUsReplyDO;
import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.job.entity.ApplyJobDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminFeaturesIntegrationTest {

    private static final String PASSWORD = "Str0ng!Passw0rd";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired UserDAO userDAO;
    @Autowired MentorPayoutAccountDAO mentorPayoutAccountDAO;
    @Autowired PaymentAuditLogDAO paymentAuditLogDAO;
    @Autowired AdminAuditLogDAO adminAuditLogDAO;
    @Autowired ContactUsDAO contactUsDAO;
    @Autowired ContactUsReplyDAO contactUsReplyDAO;
    @Autowired JobDAO jobDAO;
    @Autowired ApplyJobDAO applyJobDAO;
    @Autowired ExpiringCounterStore counterStore;

    @BeforeEach
    void setUp() {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        seedAdmin("feature-admin@test.local", AdminRole.ADMIN);
        seedAdmin("feature-finance@test.local", AdminRole.FINANCE);
        seedAdmin("feature-ops@test.local", AdminRole.OPERATIONS);
        seedAdmin("feature-support@test.local", AdminRole.SUPPORT);
        seedAdmin("feature-compliance@test.local", AdminRole.COMPLIANCE);
    }

    private void seedAdmin(String email, AdminRole role) {
        if (adminUserDAO.findByEmailAddressIgnoreCase(email).isPresent()) return;
        adminUserDAO.save(AdminUserModel.builder()
                .emailAddress(email)
                .fullName(role.name() + " Tester")
                .password(passwordEncoder.encode(PASSWORD))
                .role(role)
                .employmentStatus("ACTIVE")
                .isActive(true)
                .isUserBlocked(false)
                .isDeleted(false)
                .createdAt(System.currentTimeMillis())
                .build());
    }

    private UserDO seedMentor(String email, String fullName) {
        UserDO existing = userDAO.findByEmailAddress(email);
        if (existing != null) return existing;
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName(fullName);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setEmailVerified(true);
        u.setUserRole(Role.USER);
        return userDAO.save(u);
    }

    private String login(String email) throws Exception {
        String body = mvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("authorizationToken").asText();
    }

    @Test
    void payoutAccountRejection_endToEndAndRbac() throws Exception {
        String financeJwt = login("feature-finance@test.local");
        String opsJwt = login("feature-ops@test.local");
        String supportJwt = login("feature-support@test.local");

        UserDO mentor = seedMentor("payout-reject-mentor@test.local", "Riya Kapoor");
        long now = System.currentTimeMillis();

        MentorPayoutAccountDO pending = mentorPayoutAccountDAO.save(MentorPayoutAccountDO.builder()
                .user(mentor)
                .accountHolderName("Someone Else")
                .payoutMode("BANK_ACCOUNT")
                .bankAccountNumberEncrypted(PayoutAccountCryptoUtil.encrypt("112233445566", "jobsifarish-test-payout-aes-key-32b"))
                .maskedAccountNumber("XXXXXXXX5566")
                .ifscCode("HDFC0000123")
                .bankRegisteredName("SOMEONE ELSE")
                .verificationStatus("PENDING")
                .isPrimary(true)
                .createdAt(now)
                .updatedAt(now)
                .build());

        MentorPayoutAccountDO verified = mentorPayoutAccountDAO.save(MentorPayoutAccountDO.builder()
                .user(mentor)
                .accountHolderName("Riya Kapoor")
                .payoutMode("BANK_ACCOUNT")
                .bankAccountNumberEncrypted(PayoutAccountCryptoUtil.encrypt("998877665500", "jobsifarish-test-payout-aes-key-32b"))
                .maskedAccountNumber("XXXXXXXX5500")
                .ifscCode("ICIC0000123")
                .bankRegisteredName("RIYA KAPOOR")
                .verificationStatus("VERIFIED")
                .isPrimary(true)
                .createdAt(now)
                .updatedAt(now)
                .build());

        // Non-finance roles are rejected (403)
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pending.getId() + "/reject")
                        .header("Authorization", "Bearer " + opsJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Name mismatch\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pending.getId() + "/reject")
                        .header("Authorization", "Bearer " + supportJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Name mismatch\"}"))
                .andExpect(status().isForbidden());

        // Blank reason -> 400
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pending.getId() + "/reject")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Missing account -> 404
        mvc.perform(post("/api/admin/payment/payout-accounts/999999/reject")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Invalid account\"}"))
                .andExpect(status().isNotFound());

        // Already VERIFIED -> 409
        mvc.perform(post("/api/admin/payment/payout-accounts/" + verified.getId() + "/reject")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Should conflict\"}"))
                .andExpect(status().isConflict());

        // Success -> 200
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pending.getId() + "/reject")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Bank holder name does not match PAN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Payout account rejected"))
                .andExpect(jsonPath("$.data.verificationStatus").value("FAILED"))
                .andExpect(jsonPath("$.data.verificationNote").value("Bank holder name does not match PAN"))
                .andExpect(jsonPath("$.data.primary").value(false));

        MentorPayoutAccountDO reloaded = mentorPayoutAccountDAO.findById(pending.getId()).orElseThrow();
        assertThat(reloaded.getVerificationStatus()).isEqualTo("FAILED");
        assertThat(reloaded.isPrimary()).isFalse();

        // Already FAILED -> 409
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pending.getId() + "/reject")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Duplicate reject\"}"))
                .andExpect(status().isConflict());

        assertThat(paymentAuditLogDAO.findAll())
                .anyMatch(a -> "PAYOUT_ACCOUNT_REJECTED_MANUALLY".equals(a.getEventType())
                        && a.getDetails() != null
                        && a.getDetails().contains("payoutAccountId=" + pending.getId()));

        List<AdminAuditLogDO> adminLogs = adminAuditLogDAO.findAll();
        assertThat(adminLogs)
                .anyMatch(a -> "PAYOUT_ACCOUNT_REJECTED_MANUALLY".equals(a.getAction())
                        && AuditTarget.PAYMENT.name().equals(a.getTargetType())
                        && String.valueOf(pending.getId()).equals(a.getTargetId()));
    }

    @Test
    void contactUsSupport_listDetailReplyFiltersAndRbac() throws Exception {
        contactUsReplyDAO.deleteAll();
        contactUsDAO.deleteAll();

        String adminJwt = login("feature-admin@test.local");
        String opsJwt = login("feature-ops@test.local");
        String supportJwt = login("feature-support@test.local");
        String financeJwt = login("feature-finance@test.local");

        ContactUsDO olderReplied = contactUsDAO.save(ContactUsDO.builder()
                .fullName("Ananya Singh")
                .emailAddress("ananya@example.com")
                .contactNo("9811112222")
                .subject("Invoice request")
                .query("Need GST invoice for session 100%")
                .createTime(1_700_000_000_000L)
                .build());
        contactUsReplyDAO.save(ContactUsReplyDO.builder()
                .replyMessage("Sent invoice PDF to your email.")
                .replyTime(1_700_000_050_000L)
                .contactUsDO(olderReplied)
                .build());

        ContactUsDO newerUnreplied = contactUsDAO.save(ContactUsDO.builder()
                .fullName("Vikram Joshi")
                .emailAddress("vikram@example.com")
                .contactNo("9822223333")
                .subject("Mentor onboarding")
                .query("How long does KYC take?")
                .createTime(1_700_000_200_000L)
                .build());

        // FINANCE blocked from both list and reply
        mvc.perform(get("/api/admin/contact-us").header("Authorization", "Bearer " + financeJwt))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/contact-us/" + newerUnreplied.getContactUsId() + "/reply")
                        .header("Authorization", "Bearer " + financeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"replyMessage\":\"Finance try\"}"))
                .andExpect(status().isForbidden());

        // SUPPORT can inspect (GET) but cannot mutate/reply (POST -> 403)
        JsonNode listRes = objectMapper.readTree(mvc.perform(get("/api/admin/contact-us")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("pageNo", "1")
                        .param("noOfRecords", "10"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(listRes.path("page").path("pageNo").asInt()).isEqualTo(1);
        assertThat(listRes.path("page").path("totalRecords").asLong()).isEqualTo(2L);
        assertThat(listRes.path("data").get(0).path("inquiryId").asLong()).isEqualTo(newerUnreplied.getContactUsId());
        assertThat(listRes.path("data").get(0).path("replied").asBoolean()).isFalse();
        assertThat(listRes.path("data").get(1).path("inquiryId").asLong()).isEqualTo(olderReplied.getContactUsId());
        assertThat(listRes.path("data").get(1).path("replied").asBoolean()).isTrue();
        assertThat(listRes.path("data").get(1).path("replyCount").asLong()).isEqualTo(1L);

        // Filter replied=false & replied=true
        mvc.perform(get("/api/admin/contact-us")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("replied", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1))
                .andExpect(jsonPath("$.data[0].inquiryId").value(newerUnreplied.getContactUsId()));
        mvc.perform(get("/api/admin/contact-us")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("replied", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1))
                .andExpect(jsonPath("$.data[0].inquiryId").value(olderReplied.getContactUsId()));

        // Keyword search escapes LIKE wildcards literally
        mvc.perform(get("/api/admin/contact-us")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("query", "100%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1))
                .andExpect(jsonPath("$.data[0].inquiryId").value(olderReplied.getContactUsId()));
        mvc.perform(get("/api/admin/contact-us")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("query", "1_0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(0));

        // SUPPORT detail & missing 404
        mvc.perform(get("/api/admin/contact-us/" + olderReplied.getContactUsId())
                        .header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replied").value(true))
                .andExpect(jsonPath("$.data.replies[0].replyMessage").value("Sent invoice PDF to your email."));
        mvc.perform(get("/api/admin/contact-us/999999")
                        .header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isNotFound());

        // SUPPORT can reply. No SMTP account in tests, so the email fails: the reply is still saved and the
        // response says the email was not sent instead of claiming success
        mvc.perform(post("/api/admin/contact-us/" + olderReplied.getContactUsId() + "/reply")
                        .header("Authorization", "Bearer " + supportJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"replyMessage\":\"Following up from support\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Reply saved, but the email could not be sent. Please contact the person another way"))
                .andExpect(jsonPath("$.data.emailSent").value(false))
                .andExpect(jsonPath("$.data.replyCount").value(2))
                .andExpect(jsonPath("$.data.replies[1].replyMessage").value("Following up from support"));
        // emailSent is only part of the reply response, not of the detail view
        mvc.perform(get("/api/admin/contact-us/" + olderReplied.getContactUsId())
                        .header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailSent").doesNotExist());

        // OPERATIONS & ADMIN can reply; blank -> 400; missing -> 404
        mvc.perform(post("/api/admin/contact-us/" + newerUnreplied.getContactUsId() + "/reply")
                        .header("Authorization", "Bearer " + opsJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"replyMessage\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/contact-us/999999/reply")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"replyMessage\":\"Hello\"}"))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/admin/contact-us/" + newerUnreplied.getContactUsId() + "/reply")
                        .header("Authorization", "Bearer " + opsJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"KYC Timeline\",\"replyMessage\":\"KYC review takes 24 hours.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replied").value(true))
                .andExpect(jsonPath("$.data.replyCount").value(1))
                .andExpect(jsonPath("$.data.replies[0].replyMessage").value("KYC review takes 24 hours."));

        assertThat(contactUsReplyDAO.countByContactUsDOContactUsId(newerUnreplied.getContactUsId())).isEqualTo(1L);
        assertThat(adminAuditLogDAO.findAll())
                .anyMatch(a -> "CONTACT_US_REPLIED".equals(a.getAction())
                        && AuditTarget.CONTACT_US.name().equals(a.getTargetType())
                        && String.valueOf(newerUnreplied.getContactUsId()).equals(a.getTargetId()));
    }

    @Test
    void platformJobApplications_listFiltersAndRbac() throws Exception {
        applyJobDAO.deleteAll();
        jobDAO.deleteAll();

        String supportJwt = login("feature-support@test.local");
        String financeJwt = login("feature-finance@test.local");

        UserDO recruiter = seedMentor("job-app-recruiter@test.local", "Karan Mehta");
        UserDO candidate1 = seedMentor("job-app-c1@test.local", "Neha Verma");
        UserDO candidate2 = seedMentor("job-app-c2@test.local", "Rohan Das");

        long now = System.currentTimeMillis();
        JobDO job1 = jobDAO.save(JobDO.builder()
                .jobTitle("Senior Java Developer")
                .companyName("Acme FinTech")
                .location("Bengaluru")
                .status(JobStatus.ACTIVE)
                .postDate(now - 5000)
                .userDO(recruiter)
                .build());
        JobDO job2 = jobDAO.save(JobDO.builder()
                .jobTitle("Product Designer")
                .companyName("PixelCraft")
                .location("Pune")
                .status(JobStatus.ACTIVE)
                .postDate(now - 4000)
                .userDO(recruiter)
                .build());

        applyJobDAO.save(ApplyJobDO.builder()
                .jobDO(job1)
                .jobAppliedBy(candidate1)
                .messageString("5 years Java experience")
                .stage(ApplicationStage.SHORTLISTED)
                .appliedDate(now - 2000)
                .build());
        applyJobDAO.save(ApplyJobDO.builder()
                .jobDO(job2)
                .jobAppliedBy(candidate2)
                .messageString("Portfolio attached")
                .stage(ApplicationStage.APPLIED)
                .appliedDate(now - 1000)
                .build());

        // FINANCE blocked (403)
        mvc.perform(get("/api/admin/jobs/applications").header("Authorization", "Bearer " + financeJwt))
                .andExpect(status().isForbidden());

        // SUPPORT allowed (200), newest first
        mvc.perform(get("/api/admin/jobs/applications")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("pageNo", "1")
                        .param("noOfRecords", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(2))
                .andExpect(jsonPath("$.data[0].candidateFullName").value("Rohan Das"))
                .andExpect(jsonPath("$.data[0].jobTitle").value("Product Designer"))
                .andExpect(jsonPath("$.data[0].currentStage").value("APPLIED"))
                .andExpect(jsonPath("$.data[1].candidateFullName").value("Neha Verma"))
                .andExpect(jsonPath("$.data[1].currentStage").value("SHORTLISTED"));

        // Filter by stage
        mvc.perform(get("/api/admin/jobs/applications")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("stage", "SHORTLISTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1))
                .andExpect(jsonPath("$.data[0].companyName").value("Acme FinTech"));

        // Filter by keyword query
        mvc.perform(get("/api/admin/jobs/applications")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("query", "pixel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1))
                .andExpect(jsonPath("$.data[0].candidateEmail").value("job-app-c2@test.local"));

        // Invalid stage -> 400
        mvc.perform(get("/api/admin/jobs/applications")
                        .header("Authorization", "Bearer " + supportJwt)
                        .param("stage", "UNKNOWN_STAGE"))
                .andExpect(status().isBadRequest());
    }
}
