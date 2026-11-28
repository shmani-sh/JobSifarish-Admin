package com.jobSifarish.message.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.message.dao.ConversationDAO;
import com.jobSifarish.message.dao.ConversationMemberDAO;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.dao.MessageDeletionDAO;
import com.jobSifarish.message.dto.*;
import com.jobSifarish.message.entity.ConversationDO;
import com.jobSifarish.message.entity.ConversationMemberDO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.message.entity.MessageDeletionDO;
import com.jobSifarish.message.enums.DeleteScope;
import com.jobSifarish.message.service.MessageService;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dto.ScheduleSessionRequest;
import com.jobSifarish.session.dto.SessionCardDTO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserFriendDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.RequiredArgsConstructor;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private static final Logger logger = LoggerFactory.getLogger(MessageServiceImpl.class);

    private final UserDAO userDAO;
    private final UserFriendDAO userFriendDAO;
    private final MessageDAO messageDAO;
    private final ConversationDAO conversationDAO;
    private final ConversationMemberDAO conversationMemberDAO;
    private final MessageDeletionDAO messageDeletionDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserAuthContext userAuthContext;

    // =========================================================================
    // MODERN 1-TO-1 MESSAGING ENGINE
    // =========================================================================

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<DirectConversationResponse>> getOrCreateDirectConversation(String participantUserId) {
        UserDO currentUser = getCurrentUser();
        Long rawParticipantId = HashIdUtil.decode(participantUserId);
        if (rawParticipantId == null) {
            try {
                rawParticipantId = Long.parseLong(participantUserId);
            } catch (Exception ignored) {
            }
        }

        if (rawParticipantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid participant user ID"));
        }

        if (currentUser.getUserId().equals(rawParticipantId)) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Cannot start a conversation with yourself"));
        }

        UserDO participantUser = userDAO.findById(rawParticipantId).orElse(null);
        if (participantUser == null || participantUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Participant user not found or unavailable"));
        }

        if (!areUsersConnected(currentUser, participantUser)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You can only message users you are connected with."));
        }

        long participantOneId = Math.min(currentUser.getUserId(), participantUser.getUserId());
        long participantTwoId = Math.max(currentUser.getUserId(), participantUser.getUserId());
        String conversationId = ChatRoomUtils.getConversationId(participantOneId, participantTwoId);

        ConversationDO conversation = conversationDAO.findDirectConversation(participantOneId, participantTwoId)
                .orElseGet(() -> {
                    long now = CommonUtils.getCurrentLongTime();
                    ConversationDO conv = ConversationDO.builder()
                            .conversationId(conversationId)
                            .type("DIRECT")
                            .participantOneId(participantOneId)
                            .participantTwoId(participantTwoId)
                            .createdByUser(currentUser)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    conv = conversationDAO.save(conv);

                    ConversationMemberDO member1 = ConversationMemberDO.builder()
                            .conversation(conv)
                            .user(currentUser)
                            .unreadCount(0)
                            .joinedAt(now)
                            .build();
                    ConversationMemberDO member2 = ConversationMemberDO.builder()
                            .conversation(conv)
                            .user(participantUser)
                            .unreadCount(0)
                            .joinedAt(now)
                            .build();
                    conversationMemberDAO.save(member1);
                    conversationMemberDAO.save(member2);

                    return conv;
                });

        DirectConversationResponse response = DirectConversationResponse.builder()
                .conversationId(conversation.getConversationId())
                .type(conversation.getType())
                .otherUserId(HashIdUtil.encodeUser(participantUser.getUserId()))
                .participantUserId(HashIdUtil.encodeUser(participantUser.getUserId()))
                .fullName(participantUser.getFullName())
                .emailAddress(participantUser.getEmailAddress())
                .profileImageUrl(participantUser.getProfileImageUrl())
                .jobProfileName(participantUser.getJobProfileName())
                .createdAt(conversation.getCreatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Conversation fetched successfully", response));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ConversationItemDTO>>> getConversations(int pageNo, int noOfRecords, Boolean isArchived) {
        UserDO currentUser = getCurrentUser();
        Pageable pageable = PageRequest.of(Math.max(0, pageNo - 1), noOfRecords);
        boolean archived = Boolean.TRUE.equals(isArchived);

        Page<ConversationMemberDO> memberPage = conversationMemberDAO.findUserConversations(currentUser, archived, pageable);
        List<ConversationItemDTO> items = new ArrayList<>();

        for (ConversationMemberDO member : memberPage.getContent()) {
            ConversationDO conv = member.getConversation();
            if (conv == null) continue;

            Long otherUserId = conv.getParticipantOneId().equals(currentUser.getUserId())
                    ? conv.getParticipantTwoId()
                    : conv.getParticipantOneId();

            UserDO otherUser = otherUserId != null ? userDAO.findById(otherUserId).orElse(null) : null;
            if (otherUser == null) continue;

            Page<MessageDO> latestVisiblePage = messageDAO.findVisibleHistoryForConversation(conv.getConversationId(), currentUser, PageRequest.of(0, 1));
            String lastMsgText = null;
            Long lastMsgTime = null;
            String lastSenderHashId = null;

            if (!latestVisiblePage.isEmpty()) {
                MessageDO latestMsg = latestVisiblePage.getContent().get(0);
                lastMsgText = latestMsg.isDeleted() ? "This message was deleted" : latestMsg.getMessage();
                lastMsgTime = latestMsg.getSendTime();
                if (latestMsg.getSenderUserDO() != null) {
                    lastSenderHashId = HashIdUtil.encode(latestMsg.getSenderUserDO().getUserId());
                }
            }

            items.add(ConversationItemDTO.builder()
                    .conversationId(conv.getConversationId())
                    .type(conv.getType())
                    .title(otherUser.getFullName())
                    .avatarUrl(otherUser.getProfileImageUrl())
                    .otherUserId(HashIdUtil.encodeUser(otherUser.getUserId()))
                    .participantUserId(HashIdUtil.encodeUser(otherUser.getUserId()))
                    .fullName(otherUser.getFullName())
                    .emailAddress(otherUser.getEmailAddress())
                    .profileImageUrl(otherUser.getProfileImageUrl())
                    .jobProfileName(otherUser.getJobProfileName())
                    .lastMessage(lastMsgText)
                    .lastMessageTime(lastMsgTime)
                    .lastSenderId(lastSenderHashId)
                    .unreadCount(member.getUnreadCount())
                    .isArchived(member.getIsArchived())
                    .isMuted(member.getIsMuted())
                    .build());
        }

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalRecords(memberPage.getTotalElements())
                .totalPages(memberPage.getTotalPages())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Conversations fetched successfully", items, pageMeta));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<List<MessageDTO>>> getConversationHistory(String recipientId, String query, int pageNo, int noOfRecords) {
        UserDO currentUser = getCurrentUser();
        ConversationContext context = resolveOrCreateConversation(recipientId, null, currentUser);
        if (context == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Conversation or user not found"));
        }

        if (pageNo < 1) pageNo = 1;
        if (noOfRecords < 1 || noOfRecords > 100) noOfRecords = 30;
        Pageable pageable = PageRequest.of(pageNo - 1, noOfRecords);

        Page<MessageDO> messagePage;
        boolean isSearch = (query != null && !query.trim().isEmpty());
        if (isSearch) {
            messagePage = messageDAO.searchConversationMessages(context.conversationId, currentUser, query.trim(), pageable);
        } else {
            messagePage = messageDAO.findVisibleHistoryForConversation(context.conversationId, currentUser, pageable);
        }

        List<MessageDTO> list = new ArrayList<>();
        for (MessageDO msg : messagePage.getContent()) {
            list.add(mapToChatMessageDTO(msg, currentUser));
        }

        if (!isSearch) {
            // Reverse so frontend gets chronological order in chat stream
            Collections.reverse(list);
        }

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalRecords(messagePage.getTotalElements())
                .totalPages(messagePage.getTotalPages())
                .build();

        String successMsg = isSearch ? "Messages searched successfully" : "Chat history fetched successfully";
        return ResponseEntity.ok(ApiResponse.success(successMsg, list, pageMeta));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MessageDTO>> sendModernMessage(String recipientId, SendMessageRequest request) {
        UserDO currentUser = getCurrentUser();
        ConversationContext context = resolveOrCreateConversation(recipientId, request.getRecipientUserId(), currentUser);
        if (context == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Recipient or conversation not found"));
        }

        if (currentUser.getUserId().equals(context.recipientUser.getUserId())) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Cannot send message to yourself"));
        }

        if (!areUsersConnected(currentUser, context.recipientUser)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You can only message users you are connected with."));
        }

        // WhatsApp-style reply quote resolution
        MessageDO replyToMsg = null;
        if (request.getReplyToMessageId() != null && !request.getReplyToMessageId().isBlank()) {
            Long rawReplyId = HashIdUtil.decode(request.getReplyToMessageId().trim());
            if (rawReplyId == null) {
                try {
                    rawReplyId = Long.parseLong(request.getReplyToMessageId().trim());
                } catch (Exception ignored) {
                }
            }
            if (rawReplyId != null) {
                replyToMsg = messageDAO.findById(rawReplyId).orElse(null);
            }
        }

        long now = CommonUtils.getCurrentLongTime();

        // 1. Save single persisted message
        MessageDO message = MessageDO.builder()
                .chatRoomId(context.conversationId)
                .senderUserDO(currentUser)
                .recievedUserDO(context.recipientUser)
                .ownerUserDO(currentUser)
                .message(request.getMessage())
                .mType(request.getMessageType() != null ? request.getMessageType() : "TEXT")
                .replyToMessage(replyToMsg)
                .sendTime(now)
                .isMessageRead(false)
                .isDeleted(false)
                .isSenderDeleted(false)
                .isRecieverDeleted(false)
                .build();
        message = messageDAO.save(message);

        // 2. Update conversation summary
        context.conversation.setLastMessage(request.getMessage());
        context.conversation.setLastMessageTime(now);
        context.conversation.setLastSenderId(currentUser.getUserId());
        context.conversation.setUpdatedAt(now);
        conversationDAO.save(context.conversation);

        // 3. Increment recipient's unread counter
        conversationMemberDAO.incrementOtherMembersUnreadCount(context.conversation, currentUser);

        // 4. Map DTO
        MessageDTO dto = mapToChatMessageDTO(message, currentUser);

        // 5. Broadcast to recipient WebSocket queue
        broadcastToUser(context.recipientUser.getEmailAddress(), dto);

        return ResponseEntity.ok(ApiResponse.success("Message sent successfully", dto));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MessageDTO>> scheduleMeetingCard(String conversationOrUserRef, ScheduleSessionRequest request) {
        UserDO currentUser = getCurrentUser();

        // Enforce Provider rule: session can be booked/scheduled only by session provider
        if (!currentUser.isAvailableForSession()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only session providers who are open for live sessions can schedule a session. Please enable live sessions in your profile."));
        }

        ConversationContext context = resolveOrCreateConversation(conversationOrUserRef, request.getRecipientUserId(), currentUser);
        if (context == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Recipient or conversation not found"));
        }

        if (currentUser.getUserId().equals(context.recipientUser.getUserId())) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Cannot schedule a session with yourself"));
        }

        if (!areUsersConnected(currentUser, context.recipientUser)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You can only message users you are connected with."));
        }

        long now = CommonUtils.getCurrentLongTime();
        double fee = request.getFeeAmount() != null ? request.getFeeAmount() : 0.0;
        String curr = request.getCurrency() != null ? request.getCurrency() : "INR";
        long startTime = request.getStartTime();
        long endTime = request.getEndTime();
        int durationMinutes = (int) Math.max(15, (endTime - startTime) / (60L * 1000L));
        double ratePerMinute = durationMinutes > 0 ? (fee / durationMinutes) : (currentUser.getSessionRatePerMinute() != null ? currentUser.getSessionRatePerMinute() : 0.0);

        // 1. Create canonical LiveSession record (Created by Provider!)
        LiveSessionDO session = LiveSessionDO.builder()
                .provider(currentUser)
                .learner(context.recipientUser)
                .createdBy(currentUser)
                .topic(request.getTopic().trim())
                .agenda(request.getAgenda() != null ? request.getAgenda().trim() : null)
                .scheduledStartTime(startTime)
                .scheduledEndTime(endTime)
                .durationMinutes(durationMinutes)
                .ratePerMinute(ratePerMinute)
                .totalAmount(fee)
                .currency(curr)
                .status(SessionStatus.REQUESTED)
                .meetingUrl(request.getMeetingUrl())
                .createdAt(now)
                .updatedAt(now)
                .build();
        session = liveSessionDAO.save(session);

        // 2. Create Message with MEETING_CARD type linking canonical LiveSession
        String summary = "📅 Scheduled: " + request.getTopic();
        MessageDO message = MessageDO.builder()
                .chatRoomId(context.conversationId)
                .senderUserDO(currentUser)
                .recievedUserDO(context.recipientUser)
                .ownerUserDO(currentUser)
                .message(summary)
                .mType("MEETING_CARD")
                .liveSession(session)
                .meetingScheduleStartTime(startTime)
                .meetingScheduleEndTime(endTime)
                .meetingComment(request.getTopic())
                .meetingRequestStatus("REQUESTED")
                .liveSessionMeetingUrl(request.getMeetingUrl())
                .sendTime(now)
                .isMessageRead(false)
                .isDeleted(false)
                .build();
        message = messageDAO.save(message);

        // 3. Update Conversation & Member counts
        context.conversation.setLastMessage(summary);
        context.conversation.setLastMessageTime(now);
        context.conversation.setLastSenderId(currentUser.getUserId());
        context.conversation.setUpdatedAt(now);
        conversationDAO.save(context.conversation);
        conversationMemberDAO.incrementOtherMembersUnreadCount(context.conversation, currentUser);

        // 4. Map DTO
        MessageDTO dto = mapToChatMessageDTO(message, currentUser);

        // 5. Broadcast real-time
        broadcastToUser(context.recipientUser.getEmailAddress(), dto);

        return ResponseEntity.ok(ApiResponse.success("Meeting scheduled successfully in chat", dto));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> markModernConversationAsRead(String recipientId) {
        UserDO currentUser = getCurrentUser();
        ConversationContext context = resolveConversation(recipientId, currentUser);
        if (context == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Conversation not found"));
        }

        long now = CommonUtils.getCurrentLongTime();
        conversationMemberDAO.markConversationAsRead(context.conversationId, currentUser, null, now);
        messageDAO.markConversationMessagesAsRead(context.conversationId, currentUser);

        return ResponseEntity.ok(ApiResponse.messageOnly(200, "Conversation marked as read"));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteModernMessage(String messageId, DeleteScope scope) {
        UserDO currentUser = getCurrentUser();
        Long rawMessageId = HashIdUtil.decode(messageId);
        if (rawMessageId == null) {
            try {
                rawMessageId = Long.parseLong(messageId);
            } catch (Exception ignored) {
            }
        }
        if (rawMessageId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid message ID"));
        }

        MessageDO message = messageDAO.findById(rawMessageId).orElse(null);
        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Message not found"));
        }

        DeleteScope effectiveScope = (scope != null) ? scope : DeleteScope.ME;
        boolean isEveryone = (effectiveScope == DeleteScope.EVERYONE);
        if (isEveryone) {
            // Only sender can delete for everyone
            if (!message.getSenderUserDO().getUserId().equals(currentUser.getUserId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "Only the sender can delete a message for everyone"));
            }
            message.setDeleted(true);
            // Soft delete preserves original message in DB so admin can view/audit if required
            messageDAO.save(message);

            if (message.getChatRoomId() != null) {
                ConversationDO conv = conversationDAO.findById(message.getChatRoomId()).orElse(null);
                if (conv != null && message.getSendTime() != null && message.getSendTime().equals(conv.getLastMessageTime())) {
                    conv.setLastMessage("This message was deleted");
                    conversationDAO.save(conv);
                }
            }

            // Optional broadcast delete event
            if (message.getRecievedUserDO() != null) {
                Map<String, Object> delEvent = Map.of(
                        "type", "MESSAGE_DELETED",
                        "messageId", HashIdUtil.encode(message.getMessageId()),
                        "conversationId", message.getChatRoomId()
                );
                messagingTemplate.convertAndSendToUser(message.getRecievedUserDO().getEmailAddress(), "/queue/messages", delEvent);
            }
        } else {
            // Delete for me
            boolean alreadyDeleted = messageDeletionDAO.isMessageDeletedForUser(message.getMessageId(), currentUser);
            if (!alreadyDeleted) {
                MessageDeletionDO deletion = MessageDeletionDO.builder()
                        .messageId(message.getMessageId())
                        .user(currentUser)
                        .deletedAt(CommonUtils.getCurrentLongTime())
                        .build();
                messageDeletionDAO.save(deletion);
            }
            if (currentUser.getUserId().equals(message.getSenderUserDO().getUserId())) {
                message.setSenderDeleted(true);
            } else {
                message.setRecieverDeleted(true);
            }
            messageDAO.save(message);
        }

        return ResponseEntity.ok(ApiResponse.messageOnly(200, "Message deleted successfully"));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> clearModernConversation(String recipientId) {
        UserDO currentUser = getCurrentUser();
        ConversationContext context = resolveConversation(recipientId, currentUser);
        if (context == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Conversation not found"));
        }

        Page<MessageDO> allMessages = messageDAO.findVisibleHistoryForConversation(context.conversationId, currentUser, PageRequest.of(0, 1000));
        long now = CommonUtils.getCurrentLongTime();

        for (MessageDO msg : allMessages.getContent()) {
            boolean alreadyDeleted = messageDeletionDAO.isMessageDeletedForUser(msg.getMessageId(), currentUser);
            if (!alreadyDeleted) {
                MessageDeletionDO deletion = MessageDeletionDO.builder()
                        .messageId(msg.getMessageId())
                        .user(currentUser)
                        .deletedAt(now)
                        .build();
                messageDeletionDAO.save(deletion);
            }
            if (currentUser.getUserId().equals(msg.getSenderUserDO().getUserId())) {
                msg.setSenderDeleted(true);
            } else {
                msg.setRecieverDeleted(true);
            }
            messageDAO.save(msg);
        }

        conversationMemberDAO.markConversationAsRead(context.conversationId, currentUser, null, now);
        return ResponseEntity.ok(ApiResponse.messageOnly(200, "Conversation cleared successfully"));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<MessageDTO>>> searchMessages(String query, String conversationId, int pageNo, int noOfRecords) {
        UserDO currentUser = getCurrentUser();
        if (query == null || query.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Search query must not be empty"));
        }
        if (pageNo < 1) pageNo = 1;
        if (noOfRecords < 1 || noOfRecords > 100) noOfRecords = 20;

        Pageable pageable = PageRequest.of(pageNo - 1, noOfRecords);
        Page<MessageDO> page;

        if (conversationId != null && !conversationId.trim().isEmpty()) {
            ConversationContext context = resolveConversation(conversationId.trim(), currentUser);
            String chatRoomId = context != null ? context.conversationId : conversationId.trim();
            page = messageDAO.searchConversationMessages(chatRoomId, currentUser, query.trim(), pageable);
        } else {
            page = messageDAO.searchVisibleMessages(currentUser, query.trim(), pageable);
        }

        List<MessageDTO> list = page.getContent().stream()
                .map(msg -> mapToChatMessageDTO(msg, currentUser))
                .toList();

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalRecords(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Messages searched successfully", list, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ChatContactDTO>>> getChatContacts(String query, int pageNo, int noOfRecords) {
        UserDO currentUser = getCurrentUser();

        // 1. Fetch active conversations for chatted contacts
        Page<ConversationMemberDO> userConvs = conversationMemberDAO.findUserConversations(currentUser, false, PageRequest.of(0, 500));
        Map<Long, ChatContactDTO> contactMap = new LinkedHashMap<>();

        for (ConversationMemberDO cm : userConvs.getContent()) {
            ConversationDO conv = cm.getConversation();
            if (conv == null) continue;

            Long otherId = conv.getParticipantOneId().equals(currentUser.getUserId()) ? conv.getParticipantTwoId() : conv.getParticipantOneId();
            UserDO otherUser = otherId != null ? userDAO.findById(otherId).orElse(null) : null;
            if (otherUser != null) {
                Page<MessageDO> latestVisiblePage = messageDAO.findVisibleHistoryForConversation(conv.getConversationId(), currentUser, PageRequest.of(0, 1));
                String lastMsgText = null;
                Long lastMsgTime = null;

                if (!latestVisiblePage.isEmpty()) {
                    MessageDO latestMsg = latestVisiblePage.getContent().get(0);
                    lastMsgText = latestMsg.isDeleted() ? "This message was deleted" : latestMsg.getMessage();
                    lastMsgTime = latestMsg.getSendTime();
                }

                ChatContactDTO dto = ChatContactDTO.builder()
                        .userId(HashIdUtil.encodeUser(otherUser.getUserId()))
                        .fullName(otherUser.getFullName())
                        .emailAddress(otherUser.getEmailAddress())
                        .profileImageUrl(otherUser.getProfileImageUrl())
                        .jobProfileName(otherUser.getJobProfileName())
                        .conversationId(conv.getConversationId())
                        .chatStatus("CHATTED")
                        .lastMessage(lastMsgText)
                        .lastMessageTime(lastMsgTime)
                        .unreadCount(cm.getUnreadCount())
                        .isConnection(false)
                        .build();
                contactMap.put(otherId, dto);
            }
        }

        // 2. Fetch accepted connections
        List<UserFriendListDO> friends = userFriendDAO.getUserFriendList(currentUser);
        if (friends != null) {
            for (UserFriendListDO ufd : friends) {
                UserDO friend = ufd.getUserDO().getUserId().equals(currentUser.getUserId()) ? ufd.getRequestedUser() : ufd.getUserDO();
                if (friend == null) continue;

                if (contactMap.containsKey(friend.getUserId())) {
                    contactMap.get(friend.getUserId()).setIsConnection(true);
                } else {
                    ChatContactDTO dto = ChatContactDTO.builder()
                            .userId(HashIdUtil.encodeUser(friend.getUserId()))
                            .fullName(friend.getFullName())
                            .emailAddress(friend.getEmailAddress())
                            .profileImageUrl(friend.getProfileImageUrl())
                            .jobProfileName(friend.getJobProfileName())
                            .conversationId(null)
                            .chatStatus("NEVER_CHATTED")
                            .lastMessage(null)
                            .lastMessageTime(null)
                            .unreadCount(0)
                            .isConnection(true)
                            .build();
                    contactMap.put(friend.getUserId(), dto);
                }
            }
        }

        // 3. Search query gets applied across every contact uniformly without filter options
        String q = query != null ? query.trim().toLowerCase() : "";

        List<ChatContactDTO> resultList = contactMap.values().stream()
                .filter(contact -> {
                    if (q.isEmpty()) {
                        return true;
                    }
                    boolean matchName = contact.getFullName() != null && contact.getFullName().toLowerCase().contains(q);
                    boolean matchJob = contact.getJobProfileName() != null && contact.getJobProfileName().toLowerCase().contains(q);
                    boolean matchEmail = contact.getEmailAddress() != null && contact.getEmailAddress().toLowerCase().contains(q);
                    return matchName || matchJob || matchEmail;
                })
                .toList();

        // 4. Pagination
        if (pageNo < 1) pageNo = 1;
        if (noOfRecords < 1 || noOfRecords > 100) noOfRecords = 20;

        int totalRecords = resultList.size();
        int fromIndex = Math.min((pageNo - 1) * noOfRecords, totalRecords);
        int toIndex = Math.min(fromIndex + noOfRecords, totalRecords);
        List<ChatContactDTO> pagedList = resultList.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) totalRecords / noOfRecords);

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalRecords(totalRecords)
                .totalPages(totalPages)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Chat contacts fetched successfully", pagedList, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Integer>> getTotalUnreadMessagesCount() {
        UserDO currentUser = getCurrentUser();
        int count = conversationMemberDAO.getTotalUnreadCountForUser(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Unread messages count fetched", count));
    }

    // =========================================================================
    // REAL-TIME WEBSOCKET PRIVATE MESSAGING
    // =========================================================================

    @Override
    @Transactional
    public void handleWebSocketPrivateMessage(String senderEmail, ChatMessageRequest request) {
        // Prefer recipientId (userId / hashId) to avoid querying by email whenever possible
        String recipientRef = request.getRecipientId();
        String content = request.getMessage();

        if (recipientRef == null || recipientRef.isBlank()) {
            logger.warn("WebSocket message dropped: recipient identifier missing from sender {}", senderEmail);
            return;
        }

        if (content == null || content.trim().isEmpty()) {
            return;
        }

        UserDO sender = userDAO.findByEmailAddress(senderEmail);
        UserDO recipient = resolveUser(recipientRef);

        if (sender == null || recipient == null) {
            logger.warn("WebSocket message dropped: sender or recipient not found ({}, {})", senderEmail, recipientRef);
            return;
        }

        if (!areUsersConnected(sender, recipient)) {
            logger.warn("WebSocket message dropped: sender {} and recipient {} are not connected friends", senderEmail, recipientRef);
            return;
        }

        long p1 = Math.min(sender.getUserId(), recipient.getUserId());
        long p2 = Math.max(sender.getUserId(), recipient.getUserId());
        String conversationId = ChatRoomUtils.getConversationId(p1, p2);
        long now = CommonUtils.getCurrentLongTime();

        ConversationDO conversation = conversationDAO.findDirectConversation(p1, p2).orElseGet(() -> {
            ConversationDO conv = conversationDAO.save(ConversationDO.builder()
                    .conversationId(conversationId)
                    .type("DIRECT")
                    .participantOneId(p1)
                    .participantTwoId(p2)
                    .createdByUser(sender)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());

            conversationMemberDAO.save(ConversationMemberDO.builder().conversation(conv).user(sender).unreadCount(0).joinedAt(now).build());
            conversationMemberDAO.save(ConversationMemberDO.builder().conversation(conv).user(recipient).unreadCount(0).joinedAt(now).build());
            return conv;
        });

        // WhatsApp-style reply quote resolution
        MessageDO replyToMsg = null;
        if (request.getReplyToMessageId() != null && !request.getReplyToMessageId().isBlank()) {
            Long rawReplyId = HashIdUtil.decode(request.getReplyToMessageId().trim());
            if (rawReplyId == null) {
                try {
                    rawReplyId = Long.parseLong(request.getReplyToMessageId().trim());
                } catch (Exception ignored) {
                }
            }
            if (rawReplyId != null) {
                replyToMsg = messageDAO.findById(rawReplyId).orElse(null);
            }
        }

        MessageDO message = messageDAO.save(MessageDO.builder()
                .chatRoomId(conversationId)
                .senderUserDO(sender)
                .recievedUserDO(recipient)
                .ownerUserDO(sender)
                .message(content.trim())
                .replyToMessage(replyToMsg)
                .mType(Constants.MESSAGE)
                .sendTime(now)
                .isMessageRead(false)
                .isDeleted(false)
                .isSenderDeleted(false)
                .isRecieverDeleted(false)
                .build());

        conversation.setLastMessage(content.trim());
        conversation.setLastMessageTime(now);
        conversation.setLastSenderId(sender.getUserId());
        conversation.setUpdatedAt(now);
        conversationDAO.save(conversation);
        conversationMemberDAO.incrementOtherMembersUnreadCount(conversation, sender);

        ChatMessageResponse response = ChatMessageResponse.builder()
                .messageId(HashIdUtil.encode(message.getMessageId()))
                .senderId(HashIdUtil.encodeUser(sender.getUserId()))
                .recipientId(HashIdUtil.encodeUser(recipient.getUserId()))
                .message(message.getMessage())
                .sendByUserEmailId(sender.getEmailAddress())
                .recieverUserEmailId(recipient.getEmailAddress())
                .sendTime(now)
                .chatRoomId(conversationId)
                .conversationId(conversationId)
                .build();

        messagingTemplate.convertAndSendToUser(recipient.getEmailAddress(), "/queue/messages", response);

        if (!sender.getEmailAddress().equalsIgnoreCase(recipient.getEmailAddress())) {
            messagingTemplate.convertAndSendToUser(sender.getEmailAddress(), "/queue/messages", response);
        }

        logger.info("Delivered WebSocket single-row message id={} from {} to {}",
                message.getMessageId(), sender.getEmailAddress(), recipient.getEmailAddress());
    }

    // =========================================================================
    // LEGACY DTO SERIALIZERS (USED BY PAYMENT / ADMIN MODULES)
    // =========================================================================

    @Override
    public JSONObject getMessageObject(MessageDO messageDO) throws JSONException {
        JSONObject jsonObject = new JSONObject();
        if (messageDO == null) return jsonObject;
        String hashedMsgId = HashIdUtil.encode(messageDO.getMessageId());
        String hashedSenderId = messageDO.getSenderUserDO() != null ? HashIdUtil.encode(messageDO.getSenderUserDO().getUserId()) : null;
        String hashedReceiverId = messageDO.getRecievedUserDO() != null ? HashIdUtil.encode(messageDO.getRecievedUserDO().getUserId()) : null;

        jsonObject.put("messageId", hashedMsgId);
        jsonObject.put(Constants.MESSAGE, messageDO.getMessage());
        jsonObject.put(Constants.MESSAGE_TIME, messageDO.getSendTime());
        jsonObject.put(Constants.SENDER_ID, hashedSenderId);
        jsonObject.put("senderId", hashedSenderId);
        jsonObject.put("senderEmail", messageDO.getSenderUserDO() != null ? messageDO.getSenderUserDO().getEmailAddress() : null);
        jsonObject.put("senderName", messageDO.getSenderUserDO() != null ? messageDO.getSenderUserDO().getFullName() : null);
        jsonObject.put(Constants.RECIEVER_ID, hashedReceiverId);
        jsonObject.put("receiverId", hashedReceiverId);
        jsonObject.put("receiverId", hashedReceiverId);
        jsonObject.put("receiverEmail", messageDO.getRecievedUserDO() != null ? messageDO.getRecievedUserDO().getEmailAddress() : null);
        jsonObject.put("receiverName", messageDO.getRecievedUserDO() != null ? messageDO.getRecievedUserDO().getFullName() : null);
        jsonObject.put("isMessageRead", messageDO.isMessageRead());
        jsonObject.put("isDeleted", messageDO.isDeleted());
        jsonObject.put("isSenderDeleted", messageDO.isSenderDeleted());
        jsonObject.put("isReceiverDeleted", messageDO.isRecieverDeleted());
        jsonObject.put("mType", messageDO.getmType());
        jsonObject.put("chatRoomId", messageDO.getChatRoomId());
        jsonObject.put("conversationId", messageDO.getChatRoomId());
        return jsonObject;
    }

    @Override
    public void getMessageJSONObject(Page<MessageDO> messageDOs, JSONArray dataArray) throws JSONException {
        if (messageDOs == null) return;
        for (MessageDO messageDO : messageDOs.getContent()) {
            JSONObject jsonObject = getMessageObject(messageDO);
            dataArray.put(jsonObject);
        }
    }

    // =========================================================================
    // HELPER MAPPERS & RESOLVERS
    // =========================================================================

    private MessageDTO mapToChatMessageDTO(MessageDO msg, UserDO currentUser) {
        boolean isSelf = msg.getSenderUserDO() != null && msg.getSenderUserDO().getUserId().equals(currentUser.getUserId());
        String content = msg.isDeleted() ? "This message was deleted" : msg.getMessage();

        SessionCardDTO sessionCard = null;
        if (msg.getLiveSession() != null) {
            sessionCard = SessionCardDTO.fromEntity(msg.getLiveSession(), currentUser.getUserId());
        }

        MessageReplyDTO replyTo = null;
        if (msg.getReplyToMessage() != null) {
            MessageDO parent = msg.getReplyToMessage();
            String parentSenderId = parent.getSenderUserDO() != null ? HashIdUtil.encode(parent.getSenderUserDO().getUserId()) : null;
            String parentSenderName = parent.getSenderUserDO() != null ? parent.getSenderUserDO().getFullName() : null;
            String parentContent = parent.isDeleted() ? "This message was deleted" : parent.getMessage();

            replyTo = MessageReplyDTO.builder()
                    .messageId(HashIdUtil.encode(parent.getMessageId()))
                    .senderUserId(parentSenderId)
                    .senderFullName(parentSenderName)
                    .message(parentContent)
                    .messageType(parent.getmType())
                    .build();
        }

        return MessageDTO.builder()
                .messageId(HashIdUtil.encode(msg.getMessageId()))
                .conversationId(msg.getChatRoomId())
                .chatRoomId(msg.getChatRoomId())
                .senderUserId(msg.getSenderUserDO() != null ? HashIdUtil.encode(msg.getSenderUserDO().getUserId()) : null)
                .recipientUserId(msg.getRecievedUserDO() != null ? HashIdUtil.encode(msg.getRecievedUserDO().getUserId()) : null)
                .senderFullName(msg.getSenderUserDO() != null ? msg.getSenderUserDO().getFullName() : null)
                .message(content)
                .messageType(msg.getmType())
                .sendTime(msg.getSendTime())
                .isRead(msg.isMessageRead())
                .isDeleted(msg.isDeleted())
                .isSelf(isSelf)
                .replyTo(replyTo)
                .sessionCard(sessionCard)
                .build();
    }

    private void broadcastToUser(String recipientEmail, MessageDTO dto) {
        if (recipientEmail != null && messagingTemplate != null) {
            try {
                messagingTemplate.convertAndSendToUser(recipientEmail, "/queue/messages", dto);
            } catch (Exception ex) {
                logger.warn("Could not dispatch WebSocket event to user {}: {}", recipientEmail, ex.getMessage());
            }
        }
    }

    private ConversationContext resolveConversation(String ref, UserDO currentUser) {
        if (ref == null || ref.isBlank()) return null;

        // Try direct conversationId first
        ConversationDO conv = conversationDAO.findById(ref).orElse(null);
        if (conv != null) {
            Long otherId = conv.getParticipantOneId().equals(currentUser.getUserId())
                    ? conv.getParticipantTwoId()
                    : conv.getParticipantOneId();
            UserDO other = otherId != null ? userDAO.findById(otherId).orElse(null) : null;
            ConversationContext ctx = new ConversationContext();
            ctx.conversationId = conv.getConversationId();
            ctx.conversation = conv;
            ctx.recipientUser = other;
            return ctx;
        }

        // Try resolving as recipient userId (hashed or numeric)
        UserDO recipient = resolveUser(ref);
        if (recipient != null) {
            long p1 = Math.min(currentUser.getUserId(), recipient.getUserId());
            long p2 = Math.max(currentUser.getUserId(), recipient.getUserId());
            conv = conversationDAO.findDirectConversation(p1, p2).orElse(null);
            if (conv != null) {
                ConversationContext ctx = new ConversationContext();
                ctx.conversationId = conv.getConversationId();
                ctx.conversation = conv;
                ctx.recipientUser = recipient;
                return ctx;
            }
        }

        return null;
    }

    private ConversationContext resolveOrCreateConversation(String ref, String optionalRecipientId, UserDO currentUser) {
        ConversationContext ctx = resolveConversation(ref, currentUser);
        if (ctx != null) return ctx;

        String targetId = (optionalRecipientId != null && !optionalRecipientId.isBlank()) ? optionalRecipientId : ref;
        UserDO recipient = resolveUser(targetId);
        if (recipient == null) return null;

        long p1 = Math.min(currentUser.getUserId(), recipient.getUserId());
        long p2 = Math.max(currentUser.getUserId(), recipient.getUserId());
        String convId = ChatRoomUtils.getConversationId(p1, p2);

        long now = CommonUtils.getCurrentLongTime();
        ConversationDO conv = conversationDAO.findDirectConversation(p1, p2).orElseGet(() -> {
            ConversationDO c = ConversationDO.builder()
                    .conversationId(convId)
                    .type("DIRECT")
                    .participantOneId(p1)
                    .participantTwoId(p2)
                    .createdByUser(currentUser)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            c = conversationDAO.save(c);

            conversationMemberDAO.save(ConversationMemberDO.builder().conversation(c).user(currentUser).unreadCount(0).joinedAt(now).build());
            conversationMemberDAO.save(ConversationMemberDO.builder().conversation(c).user(recipient).unreadCount(0).joinedAt(now).build());
            return c;
        });

        ConversationContext res = new ConversationContext();
        res.conversationId = conv.getConversationId();
        res.conversation = conv;
        res.recipientUser = recipient;
        return res;
    }

    private UserDO resolveUser(String userRef) {
        if (userRef == null || userRef.isBlank()) return null;
        Long rawId = HashIdUtil.decode(userRef);
        if (rawId == null) {
            try {
                rawId = Long.parseLong(userRef);
            } catch (Exception ignored) {
            }
        }
        if (rawId != null) {
            return userDAO.findById(rawId).orElse(null);
        }
        return userDAO.findByEmailAddress(userRef);
    }

    private boolean areUsersConnected(UserDO userA, UserDO userB) {
        if (userA == null || userB == null) return false;
        if (userA.getUserId().equals(userB.getUserId())) return true;
        UserFriendListDO friendRecord = userFriendDAO.findRequestedUserDO(userA, userB);
        return friendRecord != null && friendRecord.isAccepted();
    }

    private UserDO getCurrentUser() {
        return userAuthContext.getAuthenticatedUser();
    }

    private static class ConversationContext {
        String conversationId;
        ConversationDO conversation;
        UserDO recipientUser;
    }
}
