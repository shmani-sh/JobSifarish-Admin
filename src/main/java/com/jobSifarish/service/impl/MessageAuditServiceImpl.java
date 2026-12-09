package com.jobSifarish.service.impl;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.dto.AdminMessageDTO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.service.MessageAuditService;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reading private conversations is an exceptional, investigative action. It is limited to one conversation
 * (or one pair of users) at a time, needs a written reason (optionally linked to a report/dispute), and every
 * access is written to the audit log with who looked, at what, and why. Browsing all platform messages is no
 * longer possible.
 */
@Service
@RequiredArgsConstructor
public class MessageAuditServiceImpl implements MessageAuditService {

    private final MessageDAO messageDAO;
    private final UserDAO userDAO;
    private final AdminAuditService audit;

    @Override
    @Transactional
    public Page<AdminMessageDTO> getMessages(String conversationId, String userA, String userB,
                                             String reason, String caseReference,
                                             int pageNo, int noOfRecords) {
        if (reason == null || reason.trim().length() < 10) {
            throw BusinessException.badRequest("A reason of at least 10 characters is required to read private messages");
        }
        Pageable pageable = Paging.of(pageNo, noOfRecords, 20, Sort.by(Sort.Direction.DESC, "sendTime"));

        Page<MessageDO> messages;
        String target;
        if (conversationId != null && !conversationId.isBlank()) {
            messages = messageDAO.findAllMessagesByChatRoomIdForAdmin(conversationId.trim(), pageable);
            target = "conversation:" + conversationId.trim();
        } else if (userA != null && !userA.isBlank() && userB != null && !userB.isBlank()) {
            UserDO a = resolveUser(userA);
            UserDO b = resolveUser(userB);
            messages = messageDAO.findAllMessagesBetweenUsersForAdmin(a, b, pageable);
            target = "users:" + a.getUserId() + "-" + b.getUserId();
        } else {
            throw BusinessException.badRequest("Provide a conversationId, or both userA and userB");
        }

        audit.record("PRIVATE_MESSAGES_VIEWED", AuditTarget.CONVERSATION, target, null,
                AdminAuditService.snapshot("page", pageable.getPageNumber() + 1,
                        "messagesReturned", messages.getNumberOfElements(), "caseReference", caseReference),
                reason.trim());

        return messages.map(AdminMessageDTO::from);
    }

    private UserDO resolveUser(String identifier) {
        String clean = identifier.trim();
        UserDO user = null;
        if (clean.contains("@")) {
            user = userDAO.findByEmailAddress(clean);
        } else {
            Long id = HashIdUtil.decodeOrParse(clean);
            if (id != null) user = userDAO.findById(id).orElse(null);
        }
        if (user == null) {
            throw BusinessException.notFound("User not found: " + identifier);
        }
        return user;
    }
}
