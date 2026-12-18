package com.jobSifarish;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminRefreshTokenDAO;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminEducationDetailModel;
import com.jobSifarish.admin.entity.AdminProfessionalDetailModel;
import com.jobSifarish.admin.entity.AdminRefreshTokenDO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.enums.PaymentPurpose;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.job.dao.JobReportDAO;
import com.jobSifarish.job.entity.ApplyJobDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobReportDO;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.payment.dao.*;
import com.jobSifarish.payment.entity.*;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.*;
import com.jobSifarish.user.entity.*;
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

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Exhaustive integration audit of every admin REST controller and endpoint.
 * Documents both working contracts and confirmed bugs/discrepancies via assertions.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AllAdminApisAuditTest {

    private static final String PASS = "Str0ng!Passw0rd";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;

    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminRefreshTokenDAO adminRefreshTokenDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;

    @Autowired UserDAO userDAO;
    @Autowired UserRatingDAO userRatingDAO;
    @Autowired ReportUserDAO reportUserDAO;
    @Autowired ReportDiscussionDAO reportDiscussionDAO;
    @Autowired RequestedUserForLiveSessionApprovalDAO approvalDAO;

    @Autowired JobDAO jobDAO;
    @Autowired ApplyJobDAO applyJobDAO;
    @Autowired JobReportDAO jobReportDAO;

    @Autowired LiveSessionDAO liveSessionDAO;
    @Autowired PaymentDAO paymentDAO;
    @Autowired PaymentAuditLogDAO paymentAuditLogDAO;
    @Autowired MentorPayoutAccountDAO mentorPayoutAccountDAO;
    @Autowired MentorWalletLedgerDAO mentorWalletLedgerDAO;
    @Autowired CancellationStrikeLogDAO strikeLogDAO;
    @Autowired MessageDAO messageDAO;

    private AdminUserModel adminUser;
    private AdminUserModel modUser;
    private UserDO learner;
    private UserDO mentor;
    private UserDO recruiter;
    private UserDO legacyAdminUser;

    @BeforeEach
    void setup() {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");

        adminUser = ensureAdmin("audit.admin@test.local", AdminRole.ADMIN, true, false, false);
        modUser = ensureAdmin("audit.mod@test.local", AdminRole.OPERATIONS, true, false, false);

        learner = ensureUser("audit.learner@test.local", "Audit Learner", Role.USER, false, false, false);
        mentor = ensureUser("audit.mentor@test.local", "Audit Mentor", Role.USER, true, false, false);
        recruiter = ensureUser("audit.recruiter@test.local", "Audit Recruiter", Role.RECRUITER, false, false, false);
        legacyAdminUser = ensureUser("audit.legacyadmin@test.local", "Legacy Admin", Role.ADMIN, false, false, false);
    }

    private AdminUserModel ensureAdmin(String email, AdminRole role, boolean active, boolean blocked, boolean deleted) {
        return adminUserDAO.findByEmailAddressIgnoreCase(email).orElseGet(() -> adminUserDAO.save(
                AdminUserModel.builder()
                        .emailAddress(email)
                        .fullName("Staff " + role.name())
                        .password(encoder.encode(PASS))
                        .role(role)
                        .isActive(active)
                        .isUserBlocked(blocked)
                        .isDeleted(deleted)
                        .createdAt(System.currentTimeMillis())
                        .build()));
    }

    private UserDO ensureUser(String email, String name, Role role, boolean mentorVerified, boolean blocked, boolean deleted) {
        UserDO existing = userDAO.findByEmailAddress(email);
        if (existing != null) return existing;
        UserDO u = new UserDO();
        u.setEmailAddress(email);
        u.setFullName(name);
        u.setPassword(encoder.encode(PASS));
        u.setUserRole(role);
        u.setEmailVerified(true);
        u.setMentorVerified(mentorVerified);
        u.setAvailableForSession(mentorVerified);
        u.setUserBlocked(blocked);
        u.setDeleted(deleted);
        return userDAO.save(u);
    }

    private JsonNode loginData(String email, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data");
    }

    // ------------------------------------------------------------------
    // 1. AUTH, TOKEN LIFECYCLE, LOCKOUT, PROFILE, RBAC
    // ------------------------------------------------------------------

    @Test
    void auditAuthLifecycleLockoutAndProfile() throws Exception {
        // FIXED: LoginRequest trims leading/trailing whitespace before @Email validation and logs in case-insensitively
        mvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"  AUDIT.ADMIN@TEST.LOCAL  \",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationToken").isNotEmpty());
        // Uppercase email without whitespace logs in case-insensitively
        JsonNode adminTokens = loginData("AUDIT.ADMIN@TEST.LOCAL", PASS);
        String adminJwt = adminTokens.path("authorizationToken").asText();
        String adminRefresh = adminTokens.path("refreshToken").asText();
        String modJwt = loginData(modUser.getEmailAddress(), PASS).path("authorizationToken").asText();

        // Refresh rotation: works once, old refresh invalidated on reuse
        String refreshedBody = mvc.perform(post("/api/admin/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + adminRefresh + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newJwt = om.readTree(refreshedBody).path("data").path("authorizationToken").asText();
        String newRefresh = om.readTree(refreshedBody).path("data").path("refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(adminRefresh);

        // Old refresh token reuse fails 401
        mvc.perform(post("/api/admin/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + adminRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // Blank refresh token -> 400
        mvc.perform(post("/api/admin/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Expired refresh token -> 401
        AdminUserModel tempStaff = ensureAdmin("temp.refresh@test.local", AdminRole.OPERATIONS, true, false, false);
        adminRefreshTokenDAO.save(AdminRefreshTokenDO.builder()
                .adminUser(tempStaff)
                .token("expired-token-123")
                .expiryDate(Instant.now().minusSeconds(60))
                .build());
        mvc.perform(post("/api/admin/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"expired-token-123\"}"))
                .andExpect(status().isUnauthorized());

        // Inactive / blocked / deleted admin login returns generic 401 (no enumeration)
        // Note: IpRateLimitFilter applies strict 10 req/min limit across ALL /api/admin/auth/* routes
        counterStore.reset("rl:AUTH:127.0.0.1");
        ensureAdmin("audit.blocked@test.local", AdminRole.ADMIN, true, true, false);
        ensureAdmin("audit.inactive@test.local", AdminRole.ADMIN, false, false, false);
        ensureAdmin("audit.deleted@test.local", AdminRole.ADMIN, true, false, true);
        for (String badEmail : List.of("audit.blocked@test.local", "audit.inactive@test.local", "audit.deleted@test.local", "nobody@test.local")) {
            mvc.perform(post("/api/admin/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"emailAddress\":\"" + badEmail + "\",\"password\":\"" + PASS + "\"}"))
                    .andExpect(status().isUnauthorized());
        }

        // Blocked admin presenting previously minted valid token -> rejected at JwtRequestFilter (401, not 403)
        AdminUserModel willBlock = ensureAdmin("audit.willblock@test.local", AdminRole.OPERATIONS, true, false, false);
        String willBlockJwt = loginData(willBlock.getEmailAddress(), PASS).path("authorizationToken").asText();
        AdminUserModel managedWillBlock = adminUserDAO.findById(willBlock.getAdminId()).orElseThrow();
        managedWillBlock.setUserBlocked(true);
        adminUserDAO.save(managedWillBlock);
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + willBlockJwt))
                .andExpect(status().isUnauthorized());

        // Login attempt lockout after 5 failures -> 6th attempt returns 429
        counterStore.reset("rl:AUTH:127.0.0.1");
        String lockEmail = "audit.locktest@test.local";
        ensureAdmin(lockEmail, AdminRole.OPERATIONS, true, false, false);
        counterStore.reset("login-fail:" + lockEmail);
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/admin/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"emailAddress\":\"" + lockEmail + "\",\"password\":\"WrongPass!1\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + lockEmail + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isTooManyRequests());
        counterStore.reset("login-fail:" + lockEmail);

        // Logout revokes BOTH refresh token AND stateless JWT access token immediately!
        counterStore.reset("rl:AUTH:127.0.0.1");
        String logoutTargetEmail = "audit.logout@test.local";
        ensureAdmin(logoutTargetEmail, AdminRole.OPERATIONS, true, false, false);
        JsonNode loTokens = loginData(logoutTargetEmail, PASS);
        String loJwt = loTokens.path("authorizationToken").asText();
        String loRefresh = loTokens.path("refreshToken").asText();
        mvc.perform(post("/api/admin/auth/logout").header("Authorization", "Bearer " + loJwt))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + loRefresh + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + loJwt))
                .andExpect(status().isUnauthorized());

        // Change password validations & token revocation
        counterStore.reset("rl:AUTH:127.0.0.1");
        mvc.perform(post("/api/admin/auth/change-password").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Wrong!123456\",\"newPassword\":\"N3w!Str0ngPassw0rd\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/auth/change-password").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASS + "\",\"newPassword\":\"" + PASS + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/auth/change-password").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASS + "\",\"newPassword\":\"weak\"}"))
                .andExpect(status().isBadRequest());

        // Valid change-password revokes prior JWT immediately
        AdminUserModel pwStaff = ensureAdmin("audit.pwrev@test.local", AdminRole.OPERATIONS, true, false, false);
        String pwJwt = loginData(pwStaff.getEmailAddress(), PASS).path("authorizationToken").asText();
        mvc.perform(post("/api/admin/auth/change-password").header("Authorization", "Bearer " + pwJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASS + "\",\"newPassword\":\"N3w!Str0ngPassw0rd\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + pwJwt))
                .andExpect(status().isUnauthorized());

        // Staff signup validations (FINANCE supported; USER/RECRUITER rejected)
        counterStore.reset("rl:AUTH:127.0.0.1");
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"email\":\"modtry@test.local\",\"password\":\"" + PASS + "\",\"role\":\"OPERATIONS\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Customer\",\"email\":\"cust@test.local\",\"password\":\"" + PASS + "\",\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest());
        MvcResult finRes = mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Fin Manager\",\"email\":\"fin@test.local\",\"password\":\"" + PASS + "\",\"role\":\"FINANCE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("FINANCE"))
                .andReturn();
        long finAdminId = om.readTree(finRes.getResponse().getContentAsString()).path("data").path("numericId").asLong();

        // FINANCE user can log in, view self profile, view payment overview & dashboard metrics, but cannot moderate or create staff
        counterStore.reset("rl:AUTH:127.0.0.1");
        String finJwt = loginData("fin@test.local", PASS).path("authorizationToken").asText();
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("FINANCE"));
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fundsInEscrow").exists());
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/staff").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isForbidden());

        // /api/admin/staff governance (ADMIN only): list, detail, role change, block/unblock, soft-delete/restore, guards
        mvc.perform(get("/api/admin/staff").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/staff").header("Authorization", "Bearer " + newJwt).param("role", "FINANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].email").value("fin@test.local"));
        mvc.perform(get("/api/admin/staff/" + finAdminId).header("Authorization", "Bearer " + newJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("FINANCE"));
        mvc.perform(patch("/api/admin/staff/" + finAdminId + "/status").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"Suspended for review\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isBlocked").value(true));
        // Token revoked immediately upon blocking!
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + finJwt))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/admin/staff/" + finAdminId + "/status").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":false,\"remarks\":\"Cleared\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isBlocked").value(false));
        mvc.perform(patch("/api/admin/staff/" + finAdminId + "/role").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"OPERATIONS\",\"remarks\":\"Rotated team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("OPERATIONS"));
        // Self-moderation on staff endpoints is blocked (403)
        mvc.perform(patch("/api/admin/staff/" + adminUser.getAdminId() + "/status").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"Self block\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup\",\"email\":\"audit.admin@test.local\",\"password\":\"" + PASS + "\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Created Staff\",\"email\":\"created.staff@test.local\",\"password\":\"" + PASS + "\",\"phoneNumber\":\"+919900001122\",\"employeeCode\":\"EMP-001\",\"role\":\"OPERATIONS\"}"))
                .andExpect(status().isCreated());
        // Duplicate phone & case-insensitive employeeCode -> 409
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup Phone\",\"email\":\"dupphone@test.local\",\"password\":\"" + PASS + "\",\"phoneNumber\":\"+919900001122\",\"role\":\"OPERATIONS\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/auth/signup").header("Authorization", "Bearer " + newJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dup Code\",\"email\":\"dupcode@test.local\",\"password\":\"" + PASS + "\",\"employeeCode\":\"emp-001\",\"role\":\"OPERATIONS\"}"))
                .andExpect(status().isConflict());

        // Self profile GET & PUT
        mvc.perform(get("/api/admin/profile").header("Authorization", "Bearer " + newJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("audit.admin@test.local"));

        // Self-editing role/isBlocked/isMentorVerified -> 403
        mvc.perform(put("/api/admin/profile").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());

        // Duplicate mobile number on self-profile -> 409
        mvc.perform(put("/api/admin/profile").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+919900001122\"}"))
                .andExpect(status().isConflict());

        // Valid self-profile update
        mvc.perform(put("/api/admin/profile").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Updated Mod\",\"phoneNumber\":\"+919900009999\",\"headline\":\"Lead Mod\",\"city\":\"Pune\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Updated Mod"))
                .andExpect(jsonPath("$.data.phoneNumber").value("+919900009999"));

        // FIXED: PUT /api/admin/profile validates blank fullName and oversized fields -> 400 (not 200 / 500)!
        mvc.perform(put("/api/admin/profile").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest());

        String tooLongName = "A".repeat(300);
        mvc.perform(put("/api/admin/profile").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + tooLongName + "\"}"))
                .andExpect(status().isBadRequest());

        // HTTP method mismatch / malformed JSON / invalid endpoint
        mvc.perform(get("/api/admin/auth/login"))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON).content("{invalid json"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------
    // 2. PLATFORM USERS, STRIKES, COOLDOWN, CASE-SENSITIVE LOOKUPS
    // ------------------------------------------------------------------

    @Test
    void auditPlatformUsersAndModeration() throws Exception {
        String adminJwt = loginData(adminUser.getEmailAddress(), PASS).path("authorizationToken").asText();
        String modJwt = loginData(modUser.getEmailAddress(), PASS).path("authorizationToken").asText();

        String learnerEncId = HashIdUtil.encode(learner.getUserId());
        String legacyAdminEncId = HashIdUtil.encode(legacyAdminUser.getUserId());

        // Seed strike + cooldown + rating
        learner.setBookingCooldownUntil(System.currentTimeMillis() + 3_600_000L);
        learner = userDAO.save(learner);
        strikeLogDAO.save(CancellationStrikeLogDO.builder()
                .user(learner).actorRole("LEARNER").strikeReason("LATE_CANCEL").strikeWeight(2)
                .penaltyAmount(50.0).actionTaken("COOLDOWN_SET").createdAt(System.currentTimeMillis()).build());
        userRatingDAO.save(UserRatingDO.builder()
                .ratedForUserDO(mentor).ratedByUserDO(learner).ratingValue(4.5).userRemark("Helpful")
                .createdTime(System.currentTimeMillis()).verifiedSession(true).build());

        // Directory search: all filters & sorts
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("role", "USER").param("status", "ACTIVE").param("sortBy", "email").param("sortDir", "ASC"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("role", "INVALID"))
                .andExpect(status().isBadRequest());
        // Role.FINANCE is consistently accepted across Role enum, parseRole, and Swagger docs
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("role", "FINANCE"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        // FIXED: out-of-range pagination fails fast with 400 Bad Request
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("pageNo", "0").param("noOfRecords", "10"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/platform-users").header("Authorization", "Bearer " + adminJwt)
                        .param("pageNo", "1").param("noOfRecords", "500"))
                .andExpect(status().isBadRequest());

        // Detail lookup: HashId, numeric, lowercase email, and UPPERCASE email all resolve 200 OK
        mvc.perform(get("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users/" + learner.getUserId()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users/" + learner.getEmailAddress()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/platform-users/" + learner.getEmailAddress().toUpperCase()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());

        // OPERATIONS cannot block legacy ADMIN UserDO or delete/restore any user
        mvc.perform(patch("/api/admin/platform-users/" + legacyAdminEncId + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"mod vs legacy admin\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isDeleted\":true,\"remarks\":\"mod delete attempt\"}"))
                .andExpect(status().isForbidden());

        // Block & unblock by OPERATIONS on normal user works
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"spam test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isBlocked").value(true));
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":false,\"remarks\":\"unblock test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isBlocked").value(false));

        // Status update with neither isBlocked nor isDeleted -> 400
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"missing flags\"}"))
                .andExpect(status().isBadRequest());

        // Soft delete & restore endpoints
        mvc.perform(delete("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + modJwt).param("remarks", "test"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest()); // missing remarks param
        mvc.perform(delete("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + adminJwt).param("remarks", "   "))
                .andExpect(status().isBadRequest()); // blank remarks
        mvc.perform(delete("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + adminJwt).param("remarks", "Deactivating"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDeleted").value(true));
        mvc.perform(delete("/api/admin/platform-users/" + learnerEncId).header("Authorization", "Bearer " + adminJwt).param("remarks", "Again"))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/restore")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"mod try\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/restore")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"restored\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDeleted").value(false));
        mvc.perform(patch("/api/admin/platform-users/" + learnerEncId + "/restore")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"again\"}"))
                .andExpect(status().isConflict());

        // Update user profile: block/verify guards + oversized field 500 bug
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"city\":\"Delhi\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isBlocked\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isMentorVerified\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"city\":\"Mumbai\",\"headline\":\"Staff Eng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.city").value("Mumbai"));
        // Role enum validation + reject assigning staff role on UserDO
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MENTOR\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        // FIXED: @Valid + @Size rejects oversized headline with 400 instead of 500
        mvc.perform(put("/api/admin/platform-users/" + learnerEncId + "/profile")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"headline\":\"" + "X".repeat(300) + "\"}"))
                .andExpect(status().isBadRequest());

        // Legacy ADMIN UserDO CAN be blocked once AdminUserModel has an active ADMIN (StaffGuard checks adminUserDAO.countActiveByRole == 0)
        // AND notice there are NO endpoints to block/delete/manage AdminUserModel staff accounts!
        mvc.perform(patch("/api/admin/platform-users/" + legacyAdminEncId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"Blocking legacy userdo admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isBlocked").value(true));
        // Self-moderation guard if a UserDO shares the authenticated admin's email -> 403
        UserDO sameEmailUser = ensureUser(adminUser.getEmailAddress(), "Same Email User", Role.USER, false, false, false);
        mvc.perform(patch("/api/admin/platform-users/" + HashIdUtil.encode(sameEmailUser.getUserId()) + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isBlocked\":true,\"remarks\":\"Self block\"}"))
                .andExpect(status().isForbidden());

        // Strikes & cooldown
        mvc.perform(get("/api/admin/platform-users/" + learnerEncId + "/strikes").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cooldownActive").value(true))
                .andExpect(jsonPath("$.data.strikesLast30Days").value(2));
        mvc.perform(post("/api/admin/platform-users/" + learnerEncId + "/clear-cooldown")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"mod\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/platform-users/" + learnerEncId + "/clear-cooldown")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"First offense waived\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingCooldownUntil").doesNotExist());
    }

    // ------------------------------------------------------------------
    // 3. JOBS, JOB REPORTS, DISPUTE QUEUE, DASHBOARD (@SQLRestriction BUG)
    // ------------------------------------------------------------------

    @Test
    void auditJobsJobReportsDisputesAndDashboard() throws Exception {
        String adminJwt = loginData(adminUser.getEmailAddress(), PASS).path("authorizationToken").asText();
        String modJwt = loginData(modUser.getEmailAddress(), PASS).path("authorizationToken").asText();

        JobDO activeJob = jobDAO.save(JobDO.builder()
                .jobTitle("Backend Java Engineer").companyName("Acme Corp").location("Remote")
                .description("Spring Boot role").userDO(recruiter).status(JobStatus.ACTIVE).build());
        JobDO jobToDelete = jobDAO.save(JobDO.builder()
                .jobTitle("Spam Crypto Job").companyName("Scam LLC").location("Nowhere")
                .description("Suspicious posting").userDO(recruiter).status(JobStatus.ACTIVE).build());

        applyJobDAO.save(ApplyJobDO.builder()
                .jobDO(activeJob).jobAppliedBy(learner).messageString("Interested")
                .resumePath("user/1/RESUME/cv.pdf").stage(ApplicationStage.APPLIED)
                .appliedDate(System.currentTimeMillis()).status(true).build());

        JobReportDO r1 = jobReportDAO.save(JobReportDO.builder()
                .jobDO(jobToDelete).jobReportedBy(learner).comments("Fake scam job").status("ACTIVE").build());
        JobReportDO r2 = jobReportDAO.save(JobReportDO.builder()
                .jobDO(jobToDelete).jobReportedBy(mentor).comments("Duplicate spam report").status("ACTIVE").build());
        JobReportDO rActive = jobReportDAO.save(JobReportDO.builder()
                .jobDO(activeJob).jobReportedBy(learner).comments("Minor typo report").status("ACTIVE").build());

        String activeJobEnc = HashIdUtil.encode(activeJob.getJobId());
        String deletedJobEnc = HashIdUtil.encode(jobToDelete.getJobId());
        String r1Enc = HashIdUtil.encode(r1.getJobReportId());
        String r2Enc = HashIdUtil.encode(r2.getJobReportId());
        String rActiveEnc = HashIdUtil.encode(rActive.getJobReportId());

        // List jobs, detail, applicants
        mvc.perform(get("/api/admin/jobs").header("Authorization", "Bearer " + modJwt).param("status", "ACTIVE"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/jobs/" + activeJobEnc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationsCount").value(1));
        mvc.perform(get("/api/admin/jobs/" + activeJobEnc + "/applicants").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].resumeUrl").value("user/1/RESUME/cv.pdf"));

        // Decide rActive with DISMISS
        mvc.perform(patch("/api/admin/job-reports/" + rActiveEnc + "/decision")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"DISMISS\",\"adminRemarks\":\"Posting is legitimate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"));
        // Re-deciding closed report -> 409
        mvc.perform(patch("/api/admin/job-reports/" + rActiveEnc + "/decision")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"RESOLVE\",\"adminRemarks\":\"Again\"}"))
                .andExpect(status().isConflict());

        // Decide r1 with REMOVE_JOB -> sets job status = DELETED, BUT fails to close sibling r2 because JobDO @SQLRestriction hides DELETED jobs from JobReportDAO.findActiveByJobId!
        mvc.perform(patch("/api/admin/job-reports/" + r1Enc + "/decision")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REMOVE_JOB\",\"adminRemarks\":\"Confirmed scam\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionAction").value("JOB_REMOVED"));

        // FIXED: REMOVE_JOB settles sibling r2 AND preserves job fields on reports & disputes!
        mvc.perform(get("/api/admin/job-reports/" + r2Enc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionAction").value("JOB_REMOVED"))
                .andExpect(jsonPath("$.data.jobId").value(deletedJobEnc))
                .andExpect(jsonPath("$.data.jobTitle").value("Spam Crypto Job"));

        // Contrast with CLOSE_JOB (sibling rc2 IS resolved)
        JobDO jobToClose = jobDAO.save(JobDO.builder()
                .jobTitle("Closed Job").companyName("Acme").location("Pune")
                .description("Role").userDO(recruiter).status(JobStatus.ACTIVE).build());
        JobReportDO rc1 = jobReportDAO.save(JobReportDO.builder()
                .jobDO(jobToClose).jobReportedBy(learner).comments("Filled").status("ACTIVE").build());
        JobReportDO rc2 = jobReportDAO.save(JobReportDO.builder()
                .jobDO(jobToClose).jobReportedBy(mentor).comments("Already filled").status("ACTIVE").build());
        mvc.perform(patch("/api/admin/job-reports/" + HashIdUtil.encode(rc1.getJobReportId()) + "/decision")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"CLOSE_JOB\",\"adminRemarks\":\"Closing\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionAction").value("JOB_CLOSED"));
        mvc.perform(get("/api/admin/job-reports/" + HashIdUtil.encode(rc2.getJobReportId())).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.jobTitle").value("Closed Job"));

        // FIXED: GET /api/admin/jobs?status=DELETED lists deleted jobs and detail/restore work!
        mvc.perform(get("/api/admin/jobs").header("Authorization", "Bearer " + modJwt).param("status", "DELETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalRecords").value(1));

        mvc.perform(get("/api/admin/jobs/" + deletedJobEnc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELETED"));
        mvc.perform(patch("/api/admin/jobs/" + deletedJobEnc + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\",\"remarks\":\"Restored after review\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Direct job moderation: ACTIVE -> CLOSED -> same status 409
        mvc.perform(patch("/api/admin/jobs/" + activeJobEnc + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\",\"remarks\":\"Role filled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
        mvc.perform(patch("/api/admin/jobs/" + activeJobEnc + "/status")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\",\"remarks\":\"Duplicate\"}"))
                .andExpect(status().isConflict());

        // Job report filtering with invalid jobId or invalid status -> 400 Bad Request
        mvc.perform(get("/api/admin/job-reports").header("Authorization", "Bearer " + modJwt).param("jobId", "not-an-id"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/job-reports").header("Authorization", "Bearer " + modJwt).param("status", "GARBAGE"))
                .andExpect(status().isBadRequest());

        // Dispute queue: all filters, deep paging error, counts, and preserved job metadata
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + modJwt)
                        .param("type", "ALL").param("status", "ALL"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + modJwt)
                        .param("type", "JOB_REPORT").param("status", "CLOSED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id=='" + r1Enc + "')].title").value("Job report: Spam Crypto Job"));
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + modJwt)
                        .param("type", "BAD"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + modJwt)
                        .param("status", "BAD"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/disputes").header("Authorization", "Bearer " + modJwt)
                        .param("pageNo", "100").param("noOfRecords", "20"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/disputes/counts").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk());

        // Dashboard metrics: ADMIN sees money fields, OPERATIONS does not
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grossTransactionVolume").exists());
        mvc.perform(get("/api/admin/dashboard/metrics").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grossTransactionVolume").doesNotExist());
    }

    // ------------------------------------------------------------------
    // 4. MENTOR VERIFICATIONS, REPORTS, MESSAGES, SESSIONS, AUDIT LOGS
    // ------------------------------------------------------------------

    @Test
    void auditMentorVerificationsReportsMessagesAndSessions() throws Exception {
        String adminJwt = loginData(adminUser.getEmailAddress(), PASS).path("authorizationToken").asText();
        String modJwt = loginData(modUser.getEmailAddress(), PASS).path("authorizationToken").asText();

        UserDO applicant1 = ensureUser("mv.app1@test.local", "Applicant One", Role.USER, false, false, false);
        UserDO applicant2 = ensureUser("mv.app2@test.local", "Applicant Two", Role.USER, false, true, false);
        RequestedUserForLiveSessionApprovalDO req1 = approvalDAO.save(RequestedUserForLiveSessionApprovalDO.builder()
                .requestedUserDO(applicant1).status("PENDING").proposedRatePerMinute(20.0)
                .requestedTime(System.currentTimeMillis()).build());
        RequestedUserForLiveSessionApprovalDO req2 = approvalDAO.save(RequestedUserForLiveSessionApprovalDO.builder()
                .requestedUserDO(applicant2).status("PENDING").proposedRatePerMinute(15.0)
                .requestedTime(System.currentTimeMillis()).build());

        String req1Enc = HashIdUtil.encode(req1.getRequestedId());
        String req2Enc = HashIdUtil.encode(req2.getRequestedId());

        // List & get & by-user (invalid status -> 400; mixed-case email -> 200)
        mvc.perform(get("/api/admin/mentor/verifications").header("Authorization", "Bearer " + modJwt).param("status", "PENDING"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/mentor/verifications").header("Authorization", "Bearer " + modJwt).param("status", "GARBAGE"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/mentor/verifications/" + req1Enc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/mentor/verifications/by-user/" + applicant1.getEmailAddress()).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/mentor/verifications/by-user/" + applicant1.getEmailAddress().toUpperCase()).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk());

        // Reject without remarks -> 400
        mvc.perform(patch("/api/admin/mentor/verifications/" + req1Enc).header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isApproved\":false}"))
                .andExpect(status().isBadRequest());
        // Approve blocked user -> 409
        mvc.perform(patch("/api/admin/mentor/verifications/" + req2Enc).header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isApproved\":true}"))
                .andExpect(status().isConflict());
        // Approve valid user
        mvc.perform(patch("/api/admin/mentor/verifications/" + req1Enc).header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isApproved\":true,\"remarks\":\"Verified\",\"customCommissionPercentage\":8.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
        // Re-decide already APPROVED -> 409
        mvc.perform(patch("/api/admin/mentor/verifications/" + req1Enc).header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isApproved\":false,\"remarks\":\"nope\"}"))
                .andExpect(status().isConflict());
        // Revoke: OPERATIONS -> 403, admin -> 200
        mvc.perform(post("/api/admin/mentor/verifications/" + req1Enc + "/revoke").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"mod\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/mentor/verifications/" + req1Enc + "/revoke").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"Policy breach\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        // Reports + discussion + decisions (invalid status -> 400)
        UserDO repTarget = ensureUser("rep.target@test.local", "Reported User", Role.USER, false, false, false);
        ReportUserDO repOpen = reportUserDAO.save(ReportUserDO.builder()
                .reportedByUserDO(learner).reportedToUserDO(repTarget)
                .reportType("HARASSMENT").reportComment("Rude messages")
                .reportTime(System.currentTimeMillis()).status("UNDER_REVIEW").build());
        reportDiscussionDAO.save(ReportDiscussionDO.builder()
                .reportUserDO(repOpen).senderUserDO(learner).message("Evidence attached")
                .sentTime(System.currentTimeMillis()).build());
        String repEnc = HashIdUtil.encode(repOpen.getReportUserId());

        mvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + modJwt).param("status", "ALL"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + modJwt).param("status", "GARBAGE"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reports/" + repEnc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.discussionMessages[0].message").value("Evidence attached"));
        mvc.perform(patch("/api/admin/reports/" + repEnc + "/decision").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SUSPEND_USER\",\"adminRemarks\":\"Confirmed harassment\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionAction").value("SUSPENDED"));
        // Re-decide -> 409
        mvc.perform(patch("/api/admin/reports/" + repEnc + "/decision").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"DISMISS\",\"adminRemarks\":\"too late\"}"))
                .andExpect(status().isConflict());

        // Messages audit (case-insensitive email pair lookup)
        messageDAO.save(MessageDO.builder()
                .senderUserDO(learner).recievedUserDO(mentor).chatRoomId("room-audit-1")
                .message("Secret deleted msg").mType("MESSAGE").sendTime(System.currentTimeMillis())
                .isDeleted(true).build());
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + modJwt)
                        .param("conversationId", "room-audit-1").param("reason", "Investigating report 1"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("conversationId", "room-audit-1"))
                .andExpect(status().isBadRequest()); // missing reason
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("conversationId", "room-audit-1").param("reason", "short"))
                .andExpect(status().isBadRequest()); // reason < 10 chars
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("reason", "Investigating conversation"))
                .andExpect(status().isBadRequest()); // no conversationId or userA+userB
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("conversationId", "room-audit-1").param("reason", "Investigating abuse report #1")
                        .param("caseReference", repEnc))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].deleted").value(true));
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("userA", learner.getEmailAddress()).param("userB", mentor.getEmailAddress())
                        .param("reason", "Pair lookup investigation"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/messages").header("Authorization", "Bearer " + adminJwt)
                        .param("userA", learner.getEmailAddress().toUpperCase()).param("userB", mentor.getEmailAddress())
                        .param("reason", "Pair lookup investigation"))
                .andExpect(status().isOk());

        // Sessions
        long now = System.currentTimeMillis();
        PaymentDO paidCaptured = createPayment(learner, mentor, 500.0, "SUCCESS", EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE, "CASHFREE", "pay_sess_1", "order_sess_1", now - 10_000);
        LiveSessionDO pastConfirmed = liveSessionDAO.save(LiveSessionDO.builder()
                .provider(mentor).learner(learner).createdBy(learner).topic("Java Architecture")
                .scheduledStartTime(now - 7_200_000L).scheduledEndTime(now - 3_600_000L)
                .durationMinutes(60).ratePerMinute(10.0).totalAmount(500.0)
                .status(SessionStatus.CONFIRMED).payment(paidCaptured).createdAt(now - 10_000_000L).build());
        LiveSessionDO futureRequested = liveSessionDAO.save(LiveSessionDO.builder()
                .provider(mentor).learner(learner).createdBy(learner).topic("Future Unpaid")
                .scheduledStartTime(now + 3_600_000L).scheduledEndTime(now + 7_200_000L)
                .durationMinutes(30).ratePerMinute(10.0).totalAmount(300.0)
                .status(SessionStatus.REQUESTED).createdAt(now).build());

        String pastEnc = HashIdUtil.encode(pastConfirmed.getSessionId());
        String futureEnc = HashIdUtil.encode(futureRequested.getSessionId());

        mvc.perform(get("/api/admin/sessions").header("Authorization", "Bearer " + modJwt).param("status", "ALL"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/sessions/" + pastEnc).header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/admin/sessions/" + pastEnc + "/status").header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"remarks\":\"mod try\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/sessions/" + pastEnc + "/status").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\",\"remarks\":\"invalid\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/admin/sessions/" + pastEnc + "/status").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"remarks\":\"Attended in full\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.escrowStatus").value("PAYOUT_HOLD"));
        // Cannot cancel already COMPLETED session
        mvc.perform(patch("/api/admin/sessions/" + pastEnc + "/status").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\",\"remarks\":\"too late\"}"))
                .andExpect(status().isConflict());
        // Cannot complete future/unpaid session, CAN cancel unpaid open session
        mvc.perform(patch("/api/admin/sessions/" + futureEnc + "/status").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"remarks\":\"early\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/admin/sessions/" + futureEnc + "/status").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\",\"remarks\":\"Admin cleanup\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Audit logs search
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + adminJwt)
                        .param("targetType", "session").param("adminEmail", adminUser.getEmailAddress().toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    // ------------------------------------------------------------------
    // 5. ALL 22 PAYMENT ENDPOINTS + SWAGGER / OPENAPI
    // ------------------------------------------------------------------

    @Test
    void auditAllPaymentEndpointsAndSwagger() throws Exception {
        String adminJwt = loginData(adminUser.getEmailAddress(), PASS).path("authorizationToken").asText();
        String modJwt = loginData(modUser.getEmailAddress(), PASS).path("authorizationToken").asText();
        long now = System.currentTimeMillis();

        PaymentDO pDisputed = createPayment(learner, mentor, 1000.0, "SUCCESS", EscrowStatus.DISPUTED_ON_HOLD, DisputeStatus.RAISED, "CASHFREE", "pay_disp_1", "order_disp_1", now - 5_000);
        PaymentDO pFree = createPayment(learner, mentor, 0.0, "SUCCESS", EscrowStatus.HELD_IN_ESCROW, DisputeStatus.NONE, "CASHFREE", null, "order_free_1", now - 4_000);
        PaymentDO pFailedPayout = createPayment(learner, mentor, 800.0, "SUCCESS", EscrowStatus.PAYOUT_FAILED, DisputeStatus.NONE, "CASHFREE", "pay_fail_1", "order_fail_1", now - 86_400_000L * 4);
        pFailedPayout.setExpectedPayoutDate(now - 10_000);
        pFailedPayout.setPayoutFailureReason("Bank timeout");
        paymentDAO.save(pFailedPayout);
        PaymentDO pRefundPending = createPayment(learner, mentor, 600.0, "SUCCESS", EscrowStatus.REFUND_PENDING, DisputeStatus.NONE, "CASHFREE", "pay_rp_1", "order_rp_1", now - 3_000);
        pRefundPending.setRefundId("rfnd_pend_1");
        paymentDAO.save(pRefundPending);

        // Payout account + dues + ledger
        mentor.setPendingDuesAmount(450.0);
        userDAO.save(mentor);
        mentorPayoutAccountDAO.save(MentorPayoutAccountDO.builder()
                .user(mentor).accountHolderName("Audit Mentor").payoutMode("BANK_ACCOUNT")
                .maskedAccountNumber("XXXXXX1234").ifscCode("HDFC0001234").panNumber("ABCDE1234F")
                .verificationStatus("VERIFIED").isPrimary(true).createdAt(now).build());
        mentorWalletLedgerDAO.save(MentorWalletLedgerDO.builder()
                .mentor(mentor).entryType("PENALTY_DEBIT").signedAmount(-450.0).settled(false).createdAt(now).build());

        String mentorEnc = HashIdUtil.encode(mentor.getUserId());

        // OPERATIONS blocked on payment routes
        mvc.perform(get("/api/admin/payment/transactions").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isForbidden());

        // 1. Transactions list & filters & single get
        mvc.perform(get("/api/admin/payment/transactions").header("Authorization", "Bearer " + adminJwt)
                        .param("escrowStatus", "ALL").param("disputeStatus", "ALL"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/transactions").header("Authorization", "Bearer " + adminJwt)
                        .param("escrowStatus", "BAD_STATUS"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/transactions/" + pDisputed.getPaymentId()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/transactions/not-a-number").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/transactions/999999").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNotFound());

        // 2. Overview & Summary aliases
        mvc.perform(get("/api/admin/payment/overview").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currency").value("INR"));
        mvc.perform(get("/api/admin/payment/summary").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currency").value("INR"));

        // 3. Global commission GET & PUT
        mvc.perform(get("/api/admin/payment/commission").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/payment/commission").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"commissionPercentage\":55.0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/payment/commission").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"commissionPercentage\":12.5,\"description\":\"Promo rate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commissionPercentage").value(12.5));

        // 4. Mentor commission GET & PUT
        mvc.perform(get("/api/admin/payment/mentor/" + mentorEnc + "/commission").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/mentor/" + mentor.getEmailAddress().toUpperCase() + "/commission").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/payment/mentor/" + mentorEnc + "/commission").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"commissionPercentage\":7.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commissionPercentage").value(7.5));
        mvc.perform(put("/api/admin/payment/mentor/" + mentorEnc + "/commission").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commissionPercentage").value(12.5));

        // 5. Eligible payouts & verify & disburse (real unconfigured gateway -> 503)
        mvc.perform(get("/api/admin/payment/payouts/eligible").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/payouts/" + pFailedPayout.getPaymentId() + "/verify").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isServiceUnavailable()); // 503 when keys empty
        mvc.perform(post("/api/admin/payment/payouts/" + pFailedPayout.getPaymentId() + "/disburse").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"payoutReference\":\"123\",\"payoutMethod\":\"CASH\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/payment/payouts/" + pFailedPayout.getPaymentId() + "/disburse").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"payoutReference\":\"UTR123456\",\"payoutMethod\":\"UPI\"}"))
                .andExpect(status().isServiceUnavailable());

        // 6. Refund: free session -> 200; paid without keys -> 503
        mvc.perform(post("/api/admin/payment/transactions/" + pFree.getPaymentId() + "/refund").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Free session cancel\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("REFUNDED"));
        mvc.perform(post("/api/admin/payment/transactions/" + pFailedPayout.getPaymentId() + "/refund").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Customer asked\"}"))
                .andExpect(status().isServiceUnavailable());

        // 7. Payment disputes list & resolve
        mvc.perform(get("/api/admin/payment/disputes").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/payment/disputes/" + pDisputed.getPaymentId() + "/resolve").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"RELEASE_TO_MENTOR\",\"adminNotes\":\"Verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("PAYOUT_HOLD"));
        // Verify resolveDispute records the real acting adminUserId in PaymentAuditLogDO
        List<PaymentAuditLogDO> dispAudit = paymentAuditLogDAO.findByPaymentIdOrderByCreatedAtAsc(pDisputed.getPaymentId());
        assertThat(dispAudit).isNotEmpty();
        assertThat(dispAudit.get(0).getActorUserId()).isEqualTo(adminUser.getAdminId());
        assertThat(dispAudit.get(0).getActorRole()).isEqualTo("ADMIN");

        // 8. Platform settings GET & PUT (empty {} rejected with 400 Bad Request)
        mvc.perform(get("/api/admin/payment/settings").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/payment/settings").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/payment/settings").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"escrowHoldHours\":48,\"maxStrikes30Days\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowHoldHours").value(48));

        // 9. Payment audit logs, reconcile-refund, requeue
        mvc.perform(get("/api/admin/payment/transactions/" + pDisputed.getPaymentId() + "/audit-logs").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/payment/transactions/" + pRefundPending.getPaymentId() + "/reconcile-refund").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isServiceUnavailable()); // keys not configured
        mvc.perform(post("/api/admin/payment/payouts/" + pDisputed.getPaymentId() + "/requeue").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"not failed\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/payment/payouts/" + pFailedPayout.getPaymentId() + "/requeue").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"Retrying payout\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrowStatus").value("PAYOUT_HOLD"));

        // 10. Payout account, dues, wallet, waive-dues
        mvc.perform(get("/api/admin/payment/mentor/" + mentorEnc + "/payout-account").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maskedPanNumber").value("AB*****4F"));
        mvc.perform(get("/api/admin/payment/dues").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/mentor/" + mentorEnc + "/wallet").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingDuesAmount").value(450.0));
        mvc.perform(post("/api/admin/payment/mentor/" + mentorEnc + "/waive-dues").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":150.0,\"remarks\":\"Partial waiver\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingDuesAmount").value(300.0));
        mvc.perform(post("/api/admin/payment/mentor/" + mentorEnc + "/waive-dues").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"Full remaining waiver\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingDuesAmount").value(0.0));
        mvc.perform(post("/api/admin/payment/mentor/" + mentorEnc + "/waive-dues").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remarks\":\"None left\"}"))
                .andExpect(status().isConflict());

        // 10b. Gateway fee reconciliation & Mentor payout account KYC workflow
        pDisputed.setLearnerGatewayCharge(23.6);
        pDisputed.setGatewayFeeActual(20.0);
        pDisputed.setGatewayTaxActual(3.05);
        pDisputed.setPaymentMethod("upi");
        pDisputed.setInternationalPayment(false);
        paymentDAO.save(pDisputed);

        mvc.perform(get("/api/admin/payment/gateway-fees").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/gateway-fees").header("Authorization", "Bearer " + adminJwt)
                        .param("from", "2026-12-10").param("to", "2026-12-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/gateway-fees").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payments").isNumber())
                .andExpect(jsonPath("$.data.paymentsWithFeeData").value(1))
                .andExpect(jsonPath("$.data.actualGatewayFees").value(20.0));

        MentorPayoutAccountDO pendingAcct = mentorPayoutAccountDAO.save(MentorPayoutAccountDO.builder()
                .user(mentor).accountHolderName("Audit Mentor").payoutMode("BANK_ACCOUNT")
                .bankAccountNumberEncrypted(PayoutAccountCryptoUtil.encrypt("998877665544", "jobsifarish-test-payout-aes-key-32b"))
                .maskedAccountNumber("XXXXXXXX5544").ifscCode("HDFC0001234")
                .upiId("audit@okhdfc").panNumber("ABCDE9999F")
                .bankRegisteredName("AUDIT MENTOR")
                .verificationStatus("PENDING").isPrimary(false).createdAt(now).build());

        mvc.perform(get("/api/admin/payment/payout-accounts").header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payment/payout-accounts").header("Authorization", "Bearer " + adminJwt)
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/payment/payout-accounts/pending").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/payout-accounts").header("Authorization", "Bearer " + adminJwt)
                        .param("status", "VERIFIED"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/payment/payout-accounts/" + pendingAcct.getId()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.data.bankNameMatchesProfile").value(true))
                .andExpect(jsonPath("$.data.fullDetails.bankAccountNumber").value("998877665544"));
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pendingAcct.getId() + "/reveal").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pendingAcct.getId() + "/reveal").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Support KYC ticket #9910\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.data.bankAccountNumber").value("998877665544"))
                .andExpect(jsonPath("$.data.upiId").value("audit@okhdfc"))
                .andExpect(jsonPath("$.data.panNumber").value("ABCDE9999F"));
        mvc.perform(post("/api/admin/payment/payout-accounts/" + pendingAcct.getId() + "/verify").header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"adminNotes\":\"Verified KYC docs\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.primary").value(true));
        mvc.perform(get("/api/admin/payment/payout-accounts/" + pendingAcct.getId()).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullDetails").doesNotExist());
        mvc.perform(get("/api/admin/payment/payout-accounts/999999").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNotFound());

        // 11. Swagger & OpenAPI endpoints
        mvc.perform(get("/admin/swagger"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html?url=/v3/api-docs/admin"));
        MvcResult apiDocsRes = mvc.perform(get("/v3/api-docs/admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths").isMap())
                .andExpect(jsonPath("$.components.schemas.UserProfileUpdateRequestDTO.properties.role.example").value("USER"))
                .andReturn();
        JsonNode apiDocs = om.readTree(apiDocsRes.getResponse().getContentAsString());
        assertThat(apiDocs.path("paths").size()).isGreaterThanOrEqualTo(59);
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        MvcResult initJs = mvc.perform(get("/swagger-ui/swagger-initializer.js"))
                .andExpect(status().isOk())
                .andReturn();
        String jsContent = initJs.getResponse().getContentAsString();
        assertThat(jsContent).contains("initialUrl = '/v3/api-docs/admin'");
        assertThat(jsContent).contains("/api/admin/auth/refresh");
        assertThat(jsContent).contains("/api/admin/auth/logout");
    }

    private PaymentDO createPayment(UserDO by, UserDO to, double amount, String payStatus,
                                    EscrowStatus escrow, DisputeStatus dispute, String gateway,
                                    String txnId, String orderId, long time) {
        PaymentDO p = new PaymentDO();
        p.setPaymentByUserDO(by);
        p.setPaymentReceivedUserDO(to);
        p.setPaymentAmount(amount);
        p.setSessionBaseAmount(amount);
        p.setPaymentStatus(payStatus);
        p.setEscrowStatus(escrow);
        p.setDispute(dispute);
        p.setPaymentGateway(gateway);
        p.setTransactionId(txnId);
        p.setOrderId(orderId);
        p.setPaymentPurpose(PaymentPurpose.LIVE_SESSION);
        p.setPaymentTime(time);
        return paymentDAO.save(p);
    }
}
