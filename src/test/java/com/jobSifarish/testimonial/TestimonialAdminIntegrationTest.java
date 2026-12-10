package com.jobSifarish.testimonial;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditLogDAO;
import com.jobSifarish.audit.AdminAuditLogDO;
import com.jobSifarish.security.ratelimit.ExpiringCounterStore;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.testimonial.dao.PortalReviewDAO;
import com.jobSifarish.testimonial.entity.PortalReviewDO;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import com.jobSifarish.testimonial.entity.SentimentLabel;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api/admin/testimonial: role checks, hide/show, edit approval, delete and audit entries (H2 test database). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TestimonialAdminIntegrationTest {

    private static final String PASS = "Str0ng!Passw0rd";
    private static final String URL = "/api/admin/testimonial";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired PasswordEncoder encoder;
    @Autowired ExpiringCounterStore counterStore;
    @Autowired AdminUserDAO adminUserDAO;
    @Autowired AdminAuditLogDAO auditLogDAO;
    @Autowired UserDAO userDAO;
    @Autowired PortalReviewDAO portalReviewDAO;

    private String adminJwt;
    private String opsJwt;
    private String supportJwt;
    private String financeJwt;

    @BeforeEach
    void setUp() throws Exception {
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
        adminJwt = login(ensureAdmin("testimonial.admin@test.local", AdminRole.ADMIN));
        opsJwt = login(ensureAdmin("testimonial.ops@test.local", AdminRole.OPERATIONS));
        supportJwt = login(ensureAdmin("testimonial.support@test.local", AdminRole.SUPPORT));
        financeJwt = login(ensureAdmin("testimonial.finance@test.local", AdminRole.FINANCE));
        counterStore.reset("rl:AUTH:127.0.0.1");
        counterStore.reset("rl:GENERAL:127.0.0.1");
    }

    private AdminUserModel ensureAdmin(String email, AdminRole role) {
        return adminUserDAO.findByEmailAddressIgnoreCase(email).orElseGet(() -> adminUserDAO.save(
                AdminUserModel.builder().emailAddress(email).fullName("Staff " + role.name())
                        .password(encoder.encode(PASS)).role(role).isActive(true)
                        .isUserBlocked(false).isDeleted(false).createdAt(System.currentTimeMillis()).build()));
    }

    private String login(AdminUserModel admin) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailAddress\":\"" + admin.getEmailAddress() + "\",\"password\":\"" + PASS + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();
    }

    private PortalReviewDO newTestimonial(String email, int rating, String text, ReviewEditStatus editStatus) {
        UserDO author = userDAO.findByEmailAddress(email);
        if (author == null) {
            author = new UserDO();
            author.setEmailAddress(email);
            author.setFullName("Author " + email);
            author.setPassword(encoder.encode(PASS));
            author.setUserRole(Role.USER);
            author.setEmailVerified(true);
            author = userDAO.save(author);
        }
        Long authorId = author.getUserId();
        portalReviewDAO.findAll().stream().filter(r -> r.getUser().getUserId().equals(authorId))
                .forEach(portalReviewDAO::delete);
        return portalReviewDAO.save(PortalReviewDO.builder()
                .user(author).rating(rating).comment(text).visible(true).createdAt(System.currentTimeMillis())
                .editStatus(editStatus).editCount(0)
                .sentimentScore(rating >= 4 ? 0.8 : -0.8)
                .sentimentLabel(rating >= 4 ? SentimentLabel.POSITIVE : SentimentLabel.NEGATIVE)
                .sentimentMismatch(false).build());
    }

    private static String id(PortalReviewDO r) {
        return HashIdUtil.encode(HashIdUtil.IdType.GENERIC, r.getReviewId());
    }

    private List<AdminAuditLogDO> auditFor(PortalReviewDO r, String action) {
        return auditLogDAO.findAll().stream()
                .filter(a -> "TESTIMONIAL".equals(a.getTargetType()) && String.valueOf(r.getReviewId()).equals(a.getTargetId())
                        && action.equals(a.getAction()))
                .toList();
    }

    @Test
    void rolesAreEnforced() throws Exception {
        PortalReviewDO r = newTestimonial("roles.author@test.local", 5, "Excellent portal", ReviewEditStatus.NONE);
        String hide = "{\"visible\":false,\"reason\":\"test\"}";

        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).header("Authorization", "Bearer " + financeJwt)).andExpect(status().isForbidden());
        mvc.perform(get(URL).header("Authorization", "Bearer " + supportJwt)).andExpect(status().isOk());
        mvc.perform(patch(URL + "/" + id(r) + "/visibility").header("Authorization", "Bearer " + supportJwt)
                .contentType(MediaType.APPLICATION_JSON).content(hide)).andExpect(status().isForbidden());
        mvc.perform(delete(URL + "/" + id(r)).param("reason", "x").header("Authorization", "Bearer " + opsJwt))
                .andExpect(status().isForbidden());
        assertThat(portalReviewDAO.findById(r.getReviewId())).isPresent();
    }

    @Test
    void hideAndShow_withAudit() throws Exception {
        PortalReviewDO r = newTestimonial("hide.author@test.local", 1, "Worst portal, scam", ReviewEditStatus.NONE);
        String path = URL + "/" + id(r) + "/visibility";

        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visible\":false}")).andExpect(status().isBadRequest());
        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"no visible field\"}")).andExpect(status().isBadRequest());

        MvcResult res = mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":false,\"reason\":\"Unverified fraud claim\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = om.readTree(res.getResponse().getContentAsString()).path("data");
        assertThat(data.path("visible").asBoolean()).isFalse();
        assertThat(data.path("hiddenReason").asText()).isEqualTo("Unverified fraud claim");
        assertThat(portalReviewDAO.findById(r.getReviewId()).orElseThrow().isVisible()).isFalse();
        assertThat(auditFor(r, "TESTIMONIAL_HIDDEN")).hasSize(1);

        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visible\":false,\"reason\":\"again\"}")).andExpect(status().isConflict());

        mvc.perform(patch(path).header("Authorization", "Bearer " + adminJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visible\":true}")).andExpect(status().isOk());
        assertThat(portalReviewDAO.findById(r.getReviewId()).orElseThrow().isVisible()).isTrue();
        assertThat(auditFor(r, "TESTIMONIAL_SHOWN")).hasSize(1);
    }

    @Test
    void editRequest_approveAndReject() throws Exception {
        PortalReviewDO r = newTestimonial("edit.author@test.local", 5, "Great mentors here", ReviewEditStatus.NONE);
        String path = URL + "/" + id(r) + "/edit-request";

        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true}")).andExpect(status().isConflict()); // nothing pending

        r.setEditStatus(ReviewEditStatus.REQUESTED);
        r.setEditRequestReason("Fix a typo");
        r.setEditRequestedAt(System.currentTimeMillis());
        portalReviewDAO.save(r);

        // Pending list shows it
        MvcResult pending = mvc.perform(get(URL).param("editStatus", "REQUESTED")
                .header("Authorization", "Bearer " + supportJwt)).andExpect(status().isOk()).andReturn();
        assertThat(pending.getResponse().getContentAsString()).contains("Fix a typo");

        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":false}")).andExpect(status().isBadRequest()); // reject needs remarks

        mvc.perform(patch(path).header("Authorization", "Bearer " + opsJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true,\"remarks\":\"Go ahead\"}")).andExpect(status().isOk());
        PortalReviewDO approved = portalReviewDAO.findById(r.getReviewId()).orElseThrow();
        assertThat(approved.getEditStatus()).isEqualTo(ReviewEditStatus.APPROVED);
        assertThat(approved.getEditAdminRemarks()).isEqualTo("Go ahead");
        assertThat(auditFor(r, "TESTIMONIAL_EDIT_APPROVED")).hasSize(1);

        approved.setEditStatus(ReviewEditStatus.REQUESTED);
        portalReviewDAO.save(approved);
        mvc.perform(patch(path).header("Authorization", "Bearer " + adminJwt).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":false,\"remarks\":\"Rating changes are not allowed\"}")).andExpect(status().isOk());
        assertThat(portalReviewDAO.findById(r.getReviewId()).orElseThrow().getEditStatus()).isEqualTo(ReviewEditStatus.REJECTED);
        assertThat(auditFor(r, "TESTIMONIAL_EDIT_REJECTED")).hasSize(1);
    }

    @Test
    void filtersWork() throws Exception {
        PortalReviewDO neg = newTestimonial("filter.neg@test.local", 1, "Terrible, scam portal", ReviewEditStatus.NONE);
        newTestimonial("filter.pos@test.local", 5, "Lovely mentors", ReviewEditStatus.NONE);

        String body = mvc.perform(get(URL).param("sentiment", "NEGATIVE").param("rating", "1")
                        .header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(body).contains(id(neg)).doesNotContain("Lovely mentors");

        String byEmail = mvc.perform(get(URL).param("query", "filter.pos@")
                        .header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(byEmail).contains("Lovely mentors").doesNotContain("Terrible, scam portal");

        mvc.perform(get(URL).param("rating", "9").header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("sentiment", "ANGRY").header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminDelete_needsReason_andIsAudited() throws Exception {
        PortalReviewDO r = newTestimonial("delete.author@test.local", 2, "Spam spam spam", ReviewEditStatus.NONE);

        mvc.perform(delete(URL + "/" + id(r)).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(URL + "/" + id(r)).param("reason", "  ").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isBadRequest());
        assertThat(portalReviewDAO.findById(r.getReviewId())).isPresent();

        mvc.perform(delete(URL + "/" + id(r)).param("reason", "Spam").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        assertThat(portalReviewDAO.findById(r.getReviewId())).isEmpty();
        List<AdminAuditLogDO> entries = auditFor(r, "TESTIMONIAL_DELETED");
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getBeforeState()).contains("Spam spam spam");

        mvc.perform(get(URL + "/" + id(r)).header("Authorization", "Bearer " + supportJwt))
                .andExpect(status().isNotFound());
    }
}
