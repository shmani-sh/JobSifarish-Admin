package com.jobSifarish.message.dao;

import com.jobSifarish.message.entity.MessageDeletionDO;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageDeletionDAO extends JpaRepository<MessageDeletionDO, Long> {

    @Query("SELECT md FROM MessageDeletionDO md WHERE md.messageId = :messageId AND md.user = :user")
    Optional<MessageDeletionDO> findByMessageIdAndUser(@Param("messageId") Long messageId, @Param("user") UserDO user);

    @Query("SELECT md.messageId FROM MessageDeletionDO md WHERE md.user = :user")
    List<Long> findDeletedMessageIdsForUser(@Param("user") UserDO user);

    @Query("SELECT CASE WHEN COUNT(md) > 0 THEN true ELSE false END FROM MessageDeletionDO md WHERE md.messageId = :messageId AND md.user = :user")
    boolean isMessageDeletedForUser(@Param("messageId") Long messageId, @Param("user") UserDO user);
}
