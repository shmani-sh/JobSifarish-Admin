package com.jobSifarish.message.dao;

import com.jobSifarish.message.entity.ConversationDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConversationDAO extends JpaRepository<ConversationDO, String> {

    @Query("SELECT c FROM ConversationDO c WHERE c.participantOneId = :participantOneId AND c.participantTwoId = :participantTwoId AND c.type = 'DIRECT'")
    Optional<ConversationDO> findDirectConversation(@Param("participantOneId") Long participantOneId, @Param("participantTwoId") Long participantTwoId);
}
