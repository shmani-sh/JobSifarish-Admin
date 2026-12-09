package com.jobSifarish.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dto.AdminPayoutAccountDTO;
import com.jobSifarish.payment.dto.PayoutAccountDetailsDTO;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import com.jobSifarish.payment.service.PayoutAccountAdminService;
import com.jobSifarish.payment.util.PayoutAccountCryptoUtil;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.user.entity.UserDO;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PayoutAccountAdminServiceTest {

    private static final String KEY = "k3y-for-tests-0123456789-abcdefghij";
    private static final long NOW = 1_800_000_000_000L;

    private final MentorPayoutAccountDAO accountDAO = mock(MentorPayoutAccountDAO.class);
    private final PaymentAuditLogDAO auditLogDAO = mock(PaymentAuditLogDAO.class);
    private final PayoutAccountAdminService service = new PayoutAccountAdminService(accountDAO, auditLogDAO, KEY);

    private static UserDO user(long id, String name) {
        UserDO u = new UserDO();
        u.setUserId(id);
        u.setFullName(name);
        u.setEmailAddress("user" + id + "@example.com");
        return u;
    }

    private static AdminActor adminActor(long id) {
        return new AdminActor(id, "admin" + id + "@jobsifarish.com", "ADMIN");
    }

    private static MentorPayoutAccountDO account(String bankName) {
        return MentorPayoutAccountDO.builder()
                .id(7L)
                .user(user(42L, "Asha Verma"))
                .accountHolderName("Asha Verma")
                .payoutMode("BANK_ACCOUNT")
                .bankAccountNumberEncrypted(PayoutAccountCryptoUtil.encrypt("123456789012", KEY))
                .maskedAccountNumber("XXXXXXXX9012")
                .ifscCode("HDFC0001234")
                .upiId("asha@okbank")
                .panNumber("ABCDE1234F")
                .bankRegisteredName(bankName)
                .verificationStatus("FAILED")
                .build();
    }

    @Test
    void adminView_showsBankNameAndWhetherItMatches_butNoFullNumbers() throws Exception {
        AdminPayoutAccountDTO match = PayoutAccountAdminService.toAdminView(account("VERMA ASHA"));
        AdminPayoutAccountDTO mismatch = PayoutAccountAdminService.toAdminView(account("RAHUL SINGH"));
        AdminPayoutAccountDTO unknown = PayoutAccountAdminService.toAdminView(account(null));

        assertEquals("VERMA ASHA", match.getBankRegisteredName());
        assertTrue(match.getBankNameMatchesProfile());
        assertFalse(mismatch.getBankNameMatchesProfile());
        assertNull(unknown.getBankNameMatchesProfile());
        assertEquals(42L, match.getMentorUserId());

        String json = new ObjectMapper().writeValueAsString(match);
        assertTrue(json.contains("\"maskedAccountNumber\":\"XXXXXXXX9012\""));
        assertFalse(json.contains("123456789012"));
        assertFalse(json.contains("ABCDE1234F"));
        assertFalse(json.contains("asha@okbank"));
    }

    @Test
    void list_rejectsUnknownStatus_andPendingMeansPrimaryAccounts() {
        when(accountDAO.findByVerificationStatusAndIsPrimaryTrue("PENDING")).thenReturn(List.of());
        when(accountDAO.findByVerificationStatus("FAILED")).thenReturn(List.of(account("RAHUL SINGH")));

        assertEquals(0, service.list(null).size());
        assertEquals(1, service.list("failed").size());
        assertThrows(IllegalArgumentException.class, () -> service.list("DELETED"));
    }

    @Test
    void reveal_savesAuditEntryFirst_thenReturnsFullDetails() {
        when(accountDAO.findById(7L)).thenReturn(Optional.of(account("VERMA ASHA")));

        PayoutAccountDetailsDTO details = service.reveal(7L, adminActor(1L), "Support ticket 4411", NOW).orElseThrow();

        assertEquals("123456789012", details.getBankAccountNumber());
        assertEquals("asha@okbank", details.getUpiId());
        assertEquals("ABCDE1234F", details.getPanNumber());
        assertEquals("VERMA ASHA", details.getBankRegisteredName());

        ArgumentCaptor<PaymentAuditLogDO> audit = ArgumentCaptor.forClass(PaymentAuditLogDO.class);
        verify(auditLogDAO).saveAndFlush(audit.capture());
        assertEquals(PayoutAccountAdminService.REVEAL_EVENT, audit.getValue().getEventType());
        assertEquals(1L, audit.getValue().getActorUserId());
        assertEquals("ADMIN", audit.getValue().getActorRole());
        assertTrue(audit.getValue().getDetails().contains("payoutAccountId=7"));
        assertTrue(audit.getValue().getDetails().contains("mentorUserId=42"));
        assertTrue(audit.getValue().getDetails().contains("reason=Support ticket 4411"));
        assertFalse(audit.getValue().getDetails().contains("123456789012"));
    }

    @Test
    void approvalView_unverifiedAccount_includesFullDetails_andIsAudited() {
        when(accountDAO.findById(7L)).thenReturn(Optional.of(account("VERMA ASHA")));

        AdminPayoutAccountDTO view = service.viewForApproval(7L, adminActor(1L), NOW).orElseThrow();

        assertEquals("123456789012", view.getFullDetails().getBankAccountNumber());
        assertEquals("ABCDE1234F", view.getFullDetails().getPanNumber());
        assertEquals("XXXXXXXX9012", view.getAccount().getMaskedAccountNumber());
        ArgumentCaptor<PaymentAuditLogDO> audit = ArgumentCaptor.forClass(PaymentAuditLogDO.class);
        verify(auditLogDAO).saveAndFlush(audit.capture());
        assertEquals(PayoutAccountAdminService.APPROVAL_VIEW_EVENT, audit.getValue().getEventType());
        assertTrue(audit.getValue().getDetails().contains("status=FAILED"));
    }

    @Test
    void approvalView_verifiedAccount_staysMasked_andIsNotAudited() throws Exception {
        MentorPayoutAccountDO verified = account("VERMA ASHA");
        verified.setVerificationStatus("VERIFIED");
        when(accountDAO.findById(7L)).thenReturn(Optional.of(verified));

        AdminPayoutAccountDTO view = service.viewForApproval(7L, adminActor(1L), NOW).orElseThrow();

        assertNull(view.getFullDetails());
        String json = new ObjectMapper().writeValueAsString(view);
        assertFalse(json.contains("123456789012"));
        assertFalse(json.contains("fullDetails"));
        verify(auditLogDAO, never()).saveAndFlush(any());
    }

    @Test
    void reveal_whenAuditCannotBeSaved_revealsNothing() {
        when(accountDAO.findById(7L)).thenReturn(Optional.of(account("VERMA ASHA")));
        when(auditLogDAO.saveAndFlush(any())).thenThrow(new IllegalStateException("database down"));

        assertThrows(IllegalStateException.class,
                () -> service.reveal(7L, adminActor(1L), "Support ticket 4411", NOW));
    }

    @Test
    void reveal_needsAdminAndReason_andUnknownAccountIsEmpty() {
        when(accountDAO.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.reveal(7L, null, "Support ticket 4411", NOW));
        assertThrows(IllegalArgumentException.class, () -> service.reveal(7L, adminActor(1L), " ", NOW));
        assertTrue(service.reveal(99L, adminActor(1L), "Support ticket 4411", NOW).isEmpty());
        verify(auditLogDAO, never()).saveAndFlush(any());
    }
}
