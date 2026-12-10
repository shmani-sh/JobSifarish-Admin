package com.jobSifarish.contact;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.contact.dao.ContactUsDAO;
import com.jobSifarish.contact.dao.ContactUsReplyDAO;
import com.jobSifarish.contact.dto.ContactUsDetailDTO;
import com.jobSifarish.contact.dto.ContactUsReplyRequestDTO;
import com.jobSifarish.contact.dto.ContactUsSummaryDTO;
import com.jobSifarish.contact.entity.ContactUsDO;
import com.jobSifarish.contact.entity.ContactUsReplyDO;
import com.jobSifarish.contact.service.impl.ContactUsAdminServiceImpl;
import com.jobSifarish.exception.BusinessException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContactUsAdminServiceImplTest {

    private final ContactUsDAO contactUsDAO = mock(ContactUsDAO.class);
    private final ContactUsReplyDAO contactUsReplyDAO = mock(ContactUsReplyDAO.class);
    private final AdminAuditService adminAuditService = mock(AdminAuditService.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    private ContactUsAdminServiceImpl service;
    private ContactUsDO inquiry;

    @BeforeEach
    void setUp() {
        service = new ContactUsAdminServiceImpl(contactUsDAO, contactUsReplyDAO, adminAuditService);
        ReflectionTestUtils.setField(service, "emailSender", mailSender);
        ReflectionTestUtils.setField(service, "contactUsFromEmail", "contactus.jobsifarish@gmail.com");

        inquiry = ContactUsDO.builder()
                .contactUsId(10L)
                .fullName("Aarav Sharma")
                .emailAddress("aarav@example.com")
                .contactNo("9876543210")
                .subject("Partnership Inquiry")
                .query("Looking to onboard 50 mentors.")
                .createTime(1_700_000_000_000L)
                .build();
    }

    @Test
    void listInquiries_populatesReplyCountsAndLatestReplyTime() {
        ContactUsDO unreplied = ContactUsDO.builder()
                .contactUsId(11L)
                .fullName("Meera Nair")
                .emailAddress("meera@example.com")
                .subject("Account Help")
                .query("Unable to reset password")
                .createTime(1_700_000_100_000L)
                .build();

        when(contactUsDAO.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(unreplied, inquiry)));
        when(contactUsReplyDAO.summarizeByInquiryIds(List.of(11L, 10L)))
                .thenReturn(List.<Object[]>of(new Object[]{10L, 2L, 1_700_000_500_000L}));

        Page<ContactUsSummaryDTO> page = service.listInquiries(null, null, 1, 20);

        assertEquals(2, page.getContent().size());
        ContactUsSummaryDTO first = page.getContent().get(0);
        assertEquals(11L, first.getInquiryId());
        assertFalse(first.isReplied());
        assertEquals(0L, first.getReplyCount());
        assertNull(first.getLatestReplyTime());

        ContactUsSummaryDTO second = page.getContent().get(1);
        assertEquals(10L, second.getInquiryId());
        assertTrue(second.isReplied());
        assertEquals(2L, second.getReplyCount());
        assertEquals(1_700_000_500_000L, second.getLatestReplyTime());
    }

    @Test
    void getInquiry_returnsChronologicalReplies_orThrows404WhenMissing() {
        ContactUsReplyDO r1 = ContactUsReplyDO.builder()
                .contactUsReplyId(1L)
                .replyMessage("Initial response")
                .replyTime(1_700_000_200_000L)
                .contactUsDO(inquiry)
                .build();
        ContactUsReplyDO r2 = ContactUsReplyDO.builder()
                .contactUsReplyId(2L)
                .replyMessage("Follow-up response")
                .replyTime(1_700_000_300_000L)
                .contactUsDO(inquiry)
                .build();

        when(contactUsDAO.findById(10L)).thenReturn(Optional.of(inquiry));
        when(contactUsReplyDAO.findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(10L))
                .thenReturn(List.of(r1, r2));

        ContactUsDetailDTO detail = service.getInquiry(10L);
        assertEquals(10L, detail.getInquiryId());
        assertTrue(detail.isReplied());
        assertEquals(2, detail.getReplies().size());
        assertEquals("Initial response", detail.getReplies().get(0).getReplyMessage());
        assertEquals("Follow-up response", detail.getReplies().get(1).getReplyMessage());

        when(contactUsDAO.findById(999L)).thenReturn(Optional.empty());
        BusinessException ex = assertThrows(BusinessException.class, () -> service.getInquiry(999L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void replyToInquiry_savesReplySendsEmailAndRecordsAudit() throws Exception {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        when(contactUsDAO.findById(10L)).thenReturn(Optional.of(inquiry));
        when(contactUsReplyDAO.countByContactUsDOContactUsId(10L)).thenReturn(0L);
        when(contactUsReplyDAO.save(any(ContactUsReplyDO.class))).thenAnswer(inv -> {
            ContactUsReplyDO r = inv.getArgument(0);
            r.setContactUsReplyId(77L);
            return r;
        });
        when(contactUsReplyDAO.findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(10L))
                .thenAnswer(inv -> List.of(ContactUsReplyDO.builder()
                        .contactUsReplyId(77L)
                        .replyMessage("Thanks! We have scheduled a call.")
                        .replyTime(1_700_000_400_000L)
                        .contactUsDO(inquiry)
                        .build()));

        ContactUsDetailDTO result = service.replyToInquiry(10L,
                new ContactUsReplyRequestDTO(null, "  Thanks! We have scheduled a call.  "));

        assertTrue(result.isReplied());
        assertEquals(1L, result.getReplyCount());
        assertEquals("Thanks! We have scheduled a call.", result.getReplies().get(0).getReplyMessage());
        verify(mailSender).send(mimeMessage);
        assertEquals(Boolean.TRUE, result.getEmailSent());
        assertEquals("Re: Partnership Inquiry", mimeMessage.getSubject());
        verify(adminAuditService).record(
                eq("CONTACT_US_REPLIED"),
                eq(AuditTarget.CONTACT_US),
                eq(10L),
                any(),
                any(),
                eq("Thanks! We have scheduled a call."));
    }

    @Test
    void replyToInquiry_withoutMailSender_stillPersistsAndAudits() {
        ReflectionTestUtils.setField(service, "emailSender", null);
        when(contactUsDAO.findById(10L)).thenReturn(Optional.of(inquiry));
        when(contactUsReplyDAO.countByContactUsDOContactUsId(10L)).thenReturn(0L);
        when(contactUsReplyDAO.save(any(ContactUsReplyDO.class))).thenAnswer(inv -> {
            ContactUsReplyDO r = inv.getArgument(0);
            r.setContactUsReplyId(88L);
            return r;
        });
        when(contactUsReplyDAO.findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(10L))
                .thenReturn(List.of(ContactUsReplyDO.builder()
                        .contactUsReplyId(88L)
                        .replyMessage("Saved reply")
                        .replyTime(1_700_000_400_000L)
                        .contactUsDO(inquiry)
                        .build()));

        ContactUsDetailDTO result = service.replyToInquiry(10L,
                new ContactUsReplyRequestDTO("Custom Subject", "Saved reply"));

        assertEquals(1, result.getReplies().size());
        assertEquals(Boolean.FALSE, result.getEmailSent());
        verify(adminAuditService).record(
                eq("CONTACT_US_REPLIED"),
                eq(AuditTarget.CONTACT_US),
                eq(10L),
                any(),
                any(),
                eq("Saved reply"));
    }

    @Test
    void replyToInquiry_whenMailServerFails_savesReplyAndReportsEmailNotSent() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new org.springframework.mail.MailSendException("SMTP down"))
                .when(mailSender).send(any(MimeMessage.class));
        when(contactUsDAO.findById(10L)).thenReturn(Optional.of(inquiry));
        when(contactUsReplyDAO.countByContactUsDOContactUsId(10L)).thenReturn(0L);
        when(contactUsReplyDAO.save(any(ContactUsReplyDO.class))).thenAnswer(inv -> inv.getArgument(0));
        when(contactUsReplyDAO.findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(10L))
                .thenReturn(List.of(ContactUsReplyDO.builder()
                        .contactUsReplyId(99L).replyMessage("We will call you").replyTime(1L).contactUsDO(inquiry)
                        .build()));

        ContactUsDetailDTO result = service.replyToInquiry(10L, new ContactUsReplyRequestDTO(null, "We will call you"));

        assertEquals(Boolean.FALSE, result.getEmailSent());
        verify(contactUsReplyDAO).save(any(ContactUsReplyDO.class));
    }

    @Test
    void replyToInquiry_blankMessageOrMissingInquiry_throwsAppropriateErrors() {
        BusinessException blankEx = assertThrows(BusinessException.class,
                () -> service.replyToInquiry(10L, new ContactUsReplyRequestDTO("Subj", "   ")));
        assertEquals(HttpStatus.BAD_REQUEST, blankEx.getStatus());

        when(contactUsDAO.findById(999L)).thenReturn(Optional.empty());
        BusinessException missingEx = assertThrows(BusinessException.class,
                () -> service.replyToInquiry(999L, new ContactUsReplyRequestDTO("Subj", "Hello")));
        assertEquals(HttpStatus.NOT_FOUND, missingEx.getStatus());
    }
}
