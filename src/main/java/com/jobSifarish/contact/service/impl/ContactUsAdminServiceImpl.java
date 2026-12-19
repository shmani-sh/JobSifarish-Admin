package com.jobSifarish.contact.service.impl;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.contact.dao.ContactUsDAO;
import com.jobSifarish.contact.dao.ContactUsReplyDAO;
import com.jobSifarish.contact.dto.ContactUsDetailDTO;
import com.jobSifarish.contact.dto.ContactUsReplyDTO;
import com.jobSifarish.contact.dto.ContactUsReplyRequestDTO;
import com.jobSifarish.contact.dto.ContactUsSummaryDTO;
import com.jobSifarish.contact.entity.ContactUsDO;
import com.jobSifarish.contact.entity.ContactUsReplyDO;
import com.jobSifarish.contact.service.ContactUsAdminService;
import com.jobSifarish.contact.specification.ContactUsSpecifications;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.util.Paging;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContactUsAdminServiceImpl implements ContactUsAdminService {

    private final ContactUsDAO contactUsDAO;
    private final ContactUsReplyDAO contactUsReplyDAO;
    private final AdminAuditService adminAuditService;

    @Autowired(required = false)
    private JavaMailSender emailSender;

    @Value("${contact_us_email:contactus.jobsifarish@gmail.com}")
    private String contactUsFromEmail = "contactus.jobsifarish@gmail.com";

    @Override
    @Transactional(readOnly = true)
    public Page<ContactUsSummaryDTO> listInquiries(String query, Boolean replied, int pageNo, int noOfRecords) {
        Page<ContactUsDO> page = contactUsDAO.findAll(
                ContactUsSpecifications.matching(query, replied),
                Paging.of(pageNo, noOfRecords, 20,
                        Sort.by(Sort.Direction.DESC, "createTime")
                                .and(Sort.by(Sort.Direction.DESC, "contactUsId"))));

        List<Long> ids = page.getContent().stream()
                .map(ContactUsDO::getContactUsId)
                .toList();

        Map<Long, ReplyAggregate> replyStats = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : contactUsReplyDAO.summarizeByInquiryIds(ids)) {
                Long id = ((Number) row[0]).longValue();
                long count = ((Number) row[1]).longValue();
                Long latest = row[2] != null ? ((Number) row[2]).longValue() : null;
                replyStats.put(id, new ReplyAggregate(count, latest));
            }
        }

        return page.map(inquiry -> {
            ReplyAggregate stats = replyStats.getOrDefault(inquiry.getContactUsId(), new ReplyAggregate(0L, null));
            return ContactUsSummaryDTO.builder()
                    .inquiryId(inquiry.getContactUsId())
                    .fullName(inquiry.getFullName())
                    .emailAddress(inquiry.getEmailAddress())
                    .contactNo(inquiry.getContactNo())
                    .subject(inquiry.getSubject())
                    .query(inquiry.getQuery())
                    .createTime(inquiry.getCreateTime())
                    .replied(stats.count() > 0)
                    .replyCount(stats.count())
                    .latestReplyTime(stats.latestReplyTime())
                    .build();
        });
    }

    @Override
    @Transactional(readOnly = true)
    public ContactUsDetailDTO getInquiry(Long inquiryId) {
        ContactUsDO inquiry = loadInquiry(inquiryId);
        List<ContactUsReplyDO> replies = contactUsReplyDAO
                .findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(inquiryId);
        return toDetailDTO(inquiry, replies);
    }

    @Override
    @Transactional
    public ContactUsDetailDTO replyToInquiry(Long inquiryId, ContactUsReplyRequestDTO request) {
        if (request == null || request.getReplyMessage() == null || request.getReplyMessage().isBlank()) {
            throw BusinessException.badRequest("Reply message is required");
        }
        String cleanMessage = request.getReplyMessage().trim();
        if (cleanMessage.length() > 2000) {
            throw BusinessException.badRequest("Reply message cannot exceed 2000 characters");
        }

        ContactUsDO inquiry = loadInquiry(inquiryId);
        long replyCountBefore = contactUsReplyDAO.countByContactUsDOContactUsId(inquiryId);
        long now = System.currentTimeMillis();

        ContactUsReplyDO reply = ContactUsReplyDO.builder()
                .replyMessage(cleanMessage)
                .replyTime(now)
                .contactUsDO(inquiry)
                .build();
        ContactUsReplyDO savedReply = contactUsReplyDAO.save(reply);

        String resolvedSubject = resolveSubject(request.getSubject(), inquiry.getSubject());
        boolean emailDispatched = sendReplyEmail(inquiry, resolvedSubject, cleanMessage);

        adminAuditService.record(
                "CONTACT_US_REPLIED",
                AuditTarget.CONTACT_US,
                inquiryId,
                AdminAuditService.snapshot(
                        "replied", replyCountBefore > 0,
                        "replyCount", replyCountBefore),
                AdminAuditService.snapshot(
                        "replied", true,
                        "replyCount", replyCountBefore + 1,
                        "replyId", savedReply.getContactUsReplyId(),
                        "subject", resolvedSubject,
                        "emailDispatched", emailDispatched),
                cleanMessage);

        List<ContactUsReplyDO> replies = contactUsReplyDAO
                .findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(inquiryId);
        ContactUsDetailDTO detail = toDetailDTO(inquiry, replies);
        detail.setEmailSent(emailDispatched);
        return detail;
    }

    private ContactUsDO loadInquiry(Long inquiryId) {
        return contactUsDAO.findById(inquiryId)
                .orElseThrow(() -> BusinessException.notFound("Contact inquiry not found"));
    }

    private static String resolveSubject(String requestedSubject, String inquirySubject) {
        if (requestedSubject != null && !requestedSubject.isBlank()) {
            return requestedSubject.trim();
        }
        if (inquirySubject != null && !inquirySubject.isBlank()) {
            return "Re: " + inquirySubject.trim();
        }
        return "Re: Your JobSifarish Inquiry";
    }

    private boolean sendReplyEmail(ContactUsDO inquiry, String subject, String replyMessage) {
        if (emailSender == null || inquiry.getEmailAddress() == null || inquiry.getEmailAddress().isBlank()) {
            return false;
        }
        try {
            String recipientName = HtmlUtils.htmlEscape(
                    inquiry.getFullName() != null && !inquiry.getFullName().isBlank()
                            ? inquiry.getFullName().trim()
                            : "there");
            String escapedReply = HtmlUtils.htmlEscape(replyMessage).replace("\n", "<br/>");
            String originalSubject = inquiry.getSubject() != null && !inquiry.getSubject().isBlank()
                    ? "<p style=\"margin:0 0 14px 0;font-size:13px;color:#777777\">Regarding your inquiry: <b>"
                    + HtmlUtils.htmlEscape(inquiry.getSubject().trim()) + "</b></p>"
                    : "";

            String htmlBody = com.jobSifarish.shared.mail.EmailLayout.page("Reply from JobSifarish Support",
                    "<p style=\"margin:0 0 14px 0;\">Dear " + recipientName + ",</p>"
                            + originalSubject
                            + "<p style=\"margin:0 0 14px 0;\">" + escapedReply + "</p>",
                    null);

            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(contactUsFromEmail);
            helper.setTo(inquiry.getEmailAddress().trim());
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            emailSender.send(message);
            log.info("Contact Us reply email sent for inquiry #{} to {}", inquiry.getContactUsId(), inquiry.getEmailAddress());
            return true;
        } catch (Exception e) {
            log.warn("Failed to send Contact Us reply email for inquiry #{}: {}", inquiry.getContactUsId(), e.getMessage());
            return false;
        }
    }

    private static ContactUsDetailDTO toDetailDTO(ContactUsDO inquiry, List<ContactUsReplyDO> replies) {
        List<ContactUsReplyDTO> replyDtos = replies.stream()
                .map(r -> ContactUsReplyDTO.builder()
                        .replyId(r.getContactUsReplyId())
                        .replyMessage(r.getReplyMessage())
                        .replyTime(r.getReplyTime())
                        .build())
                .toList();
        return ContactUsDetailDTO.builder()
                .inquiryId(inquiry.getContactUsId())
                .fullName(inquiry.getFullName())
                .emailAddress(inquiry.getEmailAddress())
                .contactNo(inquiry.getContactNo())
                .subject(inquiry.getSubject())
                .query(inquiry.getQuery())
                .createTime(inquiry.getCreateTime())
                .replied(!replyDtos.isEmpty())
                .replyCount(replyDtos.size())
                .replies(replyDtos)
                .build();
    }

    private record ReplyAggregate(long count, Long latestReplyTime) {
    }
}
