package com.jobSifarish.message.dao;

import com.jobSifarish.message.entity.ConversationDO;
import com.jobSifarish.message.entity.ConversationMemberDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationMemberDAO extends JpaRepository<ConversationMemberDO, Long> {

    @Query("SELECT cm FROM ConversationMemberDO cm WHERE cm.conversation.conversationId = :conversationId AND cm.user = :user")
    Optional<ConversationMemberDO> findByConversationIdAndUser(@Param("conversationId") String conversationId, @Param("user") UserDO user);

    @Query("SELECT cm FROM ConversationMemberDO cm WHERE cm.conversation.conversationId = :conversationId")
    List<ConversationMemberDO> findByConversationId(@Param("conversationId") String conversationId);

    @Query("SELECT cm FROM ConversationMemberDO cm " +
            "JOIN FETCH cm.conversation c " +
            "WHERE cm.user = :user AND cm.isArchived = :isArchived " +
            "ORDER BY c.updatedAt DESC")
    Page<ConversationMemberDO> findUserConversations(@Param("user") UserDO user, @Param("isArchived") Boolean isArchived, Pageable pageable);

    @Transactional
    @Modifying
    @Query("UPDATE ConversationMemberDO cm SET cm.unreadCount = cm.unreadCount + 1 WHERE cm.conversation = :conversation AND cm.user <> :senderUser")
    void incrementOtherMembersUnreadCount(@Param("conversation") ConversationDO conversation, @Param("senderUser") UserDO senderUser);

    @Transactional
    @Modifying
    @Query("UPDATE ConversationMemberDO cm SET cm.unreadCount = 0, cm.lastReadAt = :readTime, cm.lastReadMessageId = :lastReadMessageId WHERE cm.conversation.conversationId = :conversationId AND cm.user = :user")
    void markConversationAsRead(@Param("conversationId") String conversationId, @Param("user") UserDO user, @Param("lastReadMessageId") Long lastReadMessageId, @Param("readTime") Long readTime);

    @Query("SELECT COALESCE(SUM(cm.unreadCount), 0) FROM ConversationMemberDO cm WHERE cm.user = :user AND cm.isArchived = false")
    int getTotalUnreadCountForUser(@Param("user") UserDO user);
}
