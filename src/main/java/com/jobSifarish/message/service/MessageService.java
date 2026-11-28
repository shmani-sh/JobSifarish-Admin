package com.jobSifarish.message.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.message.dto.*;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.message.enums.DeleteScope;
import com.jobSifarish.session.dto.ScheduleSessionRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;

import java.util.List;

/**
 * Enterprise Service Interface for 1-to-1 Chat & Messaging Engine.
 */
public interface MessageService {

    /**
     * Start or fetch existing direct 1-to-1 conversation with participant user.
     */
    ResponseEntity<ApiResponse<DirectConversationResponse>> getOrCreateDirectConversation(String participantUserId);

    /**
     * Retrieve paginated conversations inbox list for authenticated user.
     */
    ResponseEntity<ApiResponse<List<ConversationItemDTO>>> getConversations(int pageNo, int noOfRecords, Boolean isArchived);

    /**
     * Retrieve paginated chronological chat history or search messages within conversation.
     * recipientId can be either recipient user hashId or conversationId.
     */
    ResponseEntity<ApiResponse<List<MessageDTO>>> getConversationHistory(String recipientId, String query, int pageNo, int noOfRecords);

    /**
     * Send message in conversation or to recipient user.
     */
    ResponseEntity<ApiResponse<MessageDTO>> sendModernMessage(String recipientId, SendMessageRequest request);

    /**
     * Schedule a live consultation meeting card inside the chat (restricted to approved session provider).
     */
    ResponseEntity<ApiResponse<MessageDTO>> scheduleMeetingCard(String recipientId, ScheduleSessionRequest request);

    /**
     * Reset unread badge counter and mark messages as read.
     */
    ResponseEntity<ApiResponse<Void>> markModernConversationAsRead(String recipientId);

    /**
     * Soft-delete message for requester (ME) or tombstone for all participants (EVERYONE).
     */
    ResponseEntity<ApiResponse<Void>> deleteModernMessage(String messageId, DeleteScope scope);

    /**
     * Clear entire chat conversation history for the requester (soft clear).
     */
    ResponseEntity<ApiResponse<Void>> clearModernConversation(String recipientId);

    /**
     * Search text in messages for current user across all conversations.
     */
    ResponseEntity<ApiResponse<List<MessageDTO>>> searchMessages(String query, String conversationId, int pageNo, int noOfRecords);

    /**
     * Search chat directory / contacts with pagination:
     * Unified search applied across every contact (friends messaged/received and connections never chatted).
     */
    ResponseEntity<ApiResponse<List<ChatContactDTO>>> getChatContacts(String query, int pageNo, int noOfRecords);

    /**
     * Get aggregate unread badge counter across all conversations for current user.
     */
    ResponseEntity<ApiResponse<Integer>> getTotalUnreadMessagesCount();

    /**
     * Process real-time 1-to-1 private chat message sent over WebSocket STOMP.
     */
    void handleWebSocketPrivateMessage(String senderEmail, ChatMessageRequest request);

    /**
     * Legacy helper used by payment/admin modules to serialize MessageDO into a JSONObject.
     */
    JSONObject getMessageObject(MessageDO messageDO) throws JSONException;

    /**
     * Legacy helper used by admin modules to serialize MessageDO page into a JSONArray.
     */
    void getMessageJSONObject(Page<MessageDO> messageDOs, JSONArray dataArray) throws JSONException;
}
