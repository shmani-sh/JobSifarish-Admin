package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the whole application (all beans, all repository queries validated) on an in-memory DB and checks
 * the security rules end to end.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminSecurityIntegrationTest {

    private static final String PASSWORD = "Str0ng!Passw0rd";

    @Autowired MockMvc mvc;
    @Autowired UserDAO userDAO;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ObjectMapper objectMapper;
    @Autowired ExpiringCounterStore counterStore;
    @Value("${jwt.secret}") String jwtSecret;
    @Value("${server.port:}") String serverPort;

    @BeforeEach
    void seedStaff() {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        seedAdmin("admin@test.local", AdminRole.ADMIN);
        seedAdmin("operations@test.local", AdminRole.OPERATIONS);
        seedAdmin("support@test.local", AdminRole.SUPPORT);
        seedAdmin("compliance@test.local", AdminRole.COMPLIANCE);
        seedAdmin("finance@test.local", AdminRole.FINANCE);
        seedPlatformUser("member@test.local", Role.USER);
    }

    private void seedAdmin(String email, AdminRole role) {
        if (adminUserDAO.findByEmailAddressIgnoreCase(email).isPresent()) return;
        AdminUserModel admin = AdminUserModel.builder()
                .emailAddress(email)
                .fullName(role.name())
                .password(passwordEncoder.encode(PASSWORD))
                .role(role)
                .employmentStatus("ACTIVE")
                .isActive(true)
                .isUserBlocked(false)
                .isDeleted(false)
                .createdAt(System.currentTimeMillis())
                .build();
        adminUserDAO.save(admin);
    }

    private void seedPlatformUser(String email, Role role) {
        if (userDAO.findByEmailAddress(email) != null) return;
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName(role.name());
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setEmailVerified(true);
        u.setUserRole(role);
        userDAO.save(u);
    }

    private String login(String email) throws Exception {
        String body = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        return json.path("data").path("authorizationToken").asText();
    }

    @Test
    void defaultPortIs8080() {
        assertThat(serverPort).isEqualTo("8080");
    }

    @Test
    void skillSetJobJoinColumnMatchesUserAppSchema() throws NoSuchFieldException {
        jakarta.persistence.JoinColumn joinColumn = com.jobSifarish.user.entity.SkillSetDO.class
                .getDeclaredField("jobDO")
                .getAnnotation(jakarta.persistence.JoinColumn.class);
        assertThat(joinColumn).isNotNull();
        assertThat(joinColumn.name()).isEqualTo("job_id");
    }

    @Test
    void publicSignupIsClosed() throws Exception {
        mvc.perform(post("/api/admin/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"email\":\"x@evil.com\",\"password\":\"Str0ng!Passw0rd\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(userDAO.findByEmailAddress("x@evil.com")).isNull();
    }

    @Test
    void operationsCannotCreateStaffTouchMoneyOrReadMessages() throws Exception {
        String token = login("operations@test.local");
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"email\":\"y@test.local\",\"password\":\"Str0ng!Passw0rd\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/dues").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + token)
                        .param("conversationId", "room-1").param("reason", "Operations check"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/platform-users/1/clear-cooldown").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"ops attempt\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/platform-users/1/strikes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void supportIsReadOnlyAndComplianceCanAuditMessages() throws Exception {
        String supportToken = login("support@test.local");
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/sessions").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/jobs").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/mentor/verifications").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        // SUPPORT is blocked from moderation mutations, private messages, and money
        mvc.perform(patch("/api/admin/platform-users/1/status").header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isBlocked\":true,\"remarks\":\"support try\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/jobs/1/status").header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\",\"remarks\":\"support try\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/reports/1/decision").header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"DISMISS\",\"adminRemarks\":\"support try\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/mentor/verifications/1").header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isApproved\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + supportToken)
                        .param("conversationId", "room-1").param("reason", "Support read try"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isForbidden());

        // COMPLIANCE can inspect audited messages and operational views, but not payment or staff management
        String complianceToken = login("compliance@test.local");
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + complianceToken)
                        .param("conversationId", "room-1").param("reason", "Investigating safety report"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + complianceToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/staff").header("Authorization", "Bearer " + complianceToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUseFinanceAndCreateStaff() throws Exception {
        String token = login("admin@test.local");
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/payment/settings").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"escrowHoldHours\":72,\"gatewayFeePercentage\":2.36}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/dues").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"New Ops\",\"email\":\"newops@test.local\",\"password\":\"Str0ng!Passw0rd\",\"role\":\"OPERATIONS\"}"))
                .andExpect(status().isCreated());
        AdminUserModel createdOps = adminUserDAO.findByEmailAddressIgnoreCase("newops@test.local").orElse(null);
        assertThat(createdOps).isNotNull();
        assertThat(createdOps.getRole()).isEqualTo(AdminRole.OPERATIONS);
        assertThat(userDAO.findByEmailAddress("newops@test.local")).isNull();
    }

    @Test
    void regularUsersCannotLogInHere() throws Exception {
        mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"member@test.local\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokensFromTheUserAppAreRejected() throws Exception {
        // same signing key, but no admin audience/scope -> what the user application issues
        String userAppToken = Jwts.builder()
                .setSubject("admin@test.local")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret
                        .getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS512)
                .compact();
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + userAppToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokensSignedWithForeignSecretAreRejected() throws Exception {
        String foreignSecret = "independent_user_app_jwt_secret_key_different_from_admin_secret_64_bytes!";
        String forgedAdminToken = Jwts.builder()
                .setSubject("admin@test.local")
                .setAudience("jobsifarish-admin")
                .claim("scope", "admin")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(foreignSecret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS512)
                .compact();
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + forgedAdminToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void oldUserAppRoutesAreNotExposed() throws Exception {
        mvc.perform(get("/api/payment/anything")).andExpect(status().isUnauthorized());
        mvc.perform(get("/chat.html")).andExpect(status().isUnauthorized());
    }

    @Test
    void everyFilteredListRunsAgainstTheDatabase() throws Exception {
        String token = login("admin@test.local");
        String[][] calls = {
                {"/api/admin/platform-users", "query=a_b&role=ALL&status=REPORTED&mentorVerified=true&emailVerified=true&sortBy=name&sortDir=ASC"},
                {"/api/admin/platform-users", "status=ACTIVE"},
                {"/api/admin/platform-users", "status=BLOCKED"},
                {"/api/admin/platform-users", "status=DELETED"},
                {"/api/admin/sessions", "query=career&status=CONFIRMED"},
                {"/api/admin/sessions", "status=DISPUTED"},
                {"/api/admin/sessions", "status=EXPIRED"},
                {"/api/admin/jobs", "query=dev&status=ACTIVE&location=pune&company=acme"},
                {"/api/admin/job-reports", "status=ACTIVE&query=spam"},
                {"/api/admin/reports", "query=abuse&status=ACTIVE&reportType=SPAM"},
                {"/api/admin/mentor/verifications", "query=rahul&status=PENDING"},
                {"/api/admin/payment/transactions", "escrowStatus=HELD_IN_ESCROW&disputeStatus=RAISED&query=order_1"},
                {"/api/admin/payment/transactions", "escrowStatus=CANCEL_COMPENSATION_PROCESSING"},
                {"/api/admin/payment/transactions", "escrowStatus=PAYOUT_FAILED"},
                {"/api/admin/payment/settings", ""},
                {"/api/admin/payment/dues", ""},
                {"/api/admin/payment/payouts/eligible", ""},
                {"/api/admin/payment/disputes", ""},
                {"/api/admin/disputes", "type=ALL&status=ALL"},
                {"/api/admin/disputes", "status=CLOSED"},
                {"/api/admin/disputes/counts", ""},
                {"/api/admin/audit-logs", "targetType=user&adminEmail=Admin@Test.local&action=x"},
        };
        for (String[] call : calls) {
            mvc.perform(get(call[0] + (call[1].isEmpty() ? "" : "?" + call[1])).header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void keywordSearchTreatsWildcardsLiterally() throws Exception {
        seedPlatformUser("discount@test.local", Role.USER);
        UserDO u = userDAO.findByEmailAddress("discount@test.local");
        u.setFullName("Flat 100% Mentor");
        userDAO.save(u);
        String token = login("admin@test.local");

        JsonNode hit = objectMapper.readTree(mvc.perform(get("/api/admin/platform-users").param("query", "100%")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(hit.path("page").path("totalRecords").asLong()).isEqualTo(1);

        // unescaped, "1_0" would match "100"
        JsonNode miss = objectMapper.readTree(mvc.perform(get("/api/admin/platform-users").param("query", "1_0")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(miss.path("page").path("totalRecords").asLong()).isZero();
    }

    @Test
    void disputeCountsAreATypedObject() throws Exception {
        String token = login("admin@test.local");
        JsonNode body = objectMapper.readTree(mvc.perform(get("/api/admin/disputes/counts")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(body.path("data").has("userReports")).isTrue();
        assertThat(body.path("data").has("jobReports")).isTrue();
        assertThat(body.path("data").has("sessionPayments")).isTrue();
        assertThat(body.path("data").has("total")).isTrue();
    }

    @Test
    void invalidFiltersReturn400NotEverything() throws Exception {
        String token = login("admin@test.local");
        mvc.perform(get("/api/admin/sessions").param("status", "IN_PROGRESS").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/jobs").param("status", "FLAGGED").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminLoginUpdatesLastLoginAndSupportsChangePasswordAndSelfProfile() throws Exception {
        seedAdmin("pwchange@test.local", AdminRole.OPERATIONS);
        String loginBody = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"pwchange@test.local\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginBody).path("data").path("authorizationToken").asText();

        AdminUserModel loggedInAdmin = adminUserDAO.findByEmailAddressIgnoreCase("pwchange@test.local").orElseThrow();
        assertThat(loggedInAdmin.getCreatedAt()).isNotNull();
        assertThat(loggedInAdmin.getLastLoginAt()).isNotNull();

        String profileBody = mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode profileData = objectMapper.readTree(profileBody).path("data");
        assertThat(profileData.path("email").asText()).isEqualTo("pwchange@test.local");
        assertThat(profileData.path("createdAt").asLong()).isGreaterThan(0L);
        assertThat(profileData.path("lastLoginAt").asLong()).isGreaterThan(0L);

        String newPassword = "N3w!Str0ngPassw0rd";
        mvc.perform(post("/api/admin/auth/change-password").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isOk());

        // Old password rejected, new password succeeds
        mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"pwchange@test.local\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"pwchange@test.local\",\"password\":\"" + newPassword + "\"}"))
                .andExpect(status().isOk());
    }
}
