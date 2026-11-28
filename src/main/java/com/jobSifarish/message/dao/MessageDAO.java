package com.jobSifarish.message.dao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.user.entity.UserDO;

/**
 * @author Manish
 * Modernized for pure single-message storage and conversation queries
 */
@Repository
public interface MessageDAO extends JpaRepository<MessageDO, Long> {

	@Query("FROM MessageDO md where (md.messageId in (?1)) order by sendTime desc")
	public MessageDO getMessageById(Long messageId);

	public MessageDO getMessageByMessageId(Long messageId);

	public List<MessageDO> findByMessageGroupId(Long messageGroupId);

	/**
	 * Modern conversation history query excluding personal deletions and respecting shared deletions.
	 */
	@Query("SELECT md FROM MessageDO md WHERE md.chatRoomId = :chatRoomId "
			+ "AND md.messageId NOT IN (SELECT del.messageId FROM MessageDeletionDO del WHERE del.user = :currentUser) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> findVisibleHistoryForConversation(@Param("chatRoomId") String chatRoomId, @Param("currentUser") UserDO currentUser, Pageable pageable);

	/**
	 * Message text search across all conversations visible to current user.
	 */
	@Query("SELECT md FROM MessageDO md WHERE "
			+ "((md.senderUserDO = :user OR md.recievedUserDO = :user)) "
			+ "AND md.isDeleted = false "
			+ "AND md.messageId NOT IN (SELECT del.messageId FROM MessageDeletionDO del WHERE del.user = :user) "
			+ "AND LOWER(md.message) LIKE LOWER(CONCAT('%', :query, '%')) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> searchVisibleMessages(@Param("user") UserDO user, @Param("query") String query, Pageable pageable);

	/**
	 * Message text search within a specific conversation visible to current user.
	 */
	@Query("SELECT md FROM MessageDO md WHERE "
			+ "md.chatRoomId = :chatRoomId "
			+ "AND ((md.senderUserDO = :user OR md.recievedUserDO = :user)) "
			+ "AND md.isDeleted = false "
			+ "AND md.messageId NOT IN (SELECT del.messageId FROM MessageDeletionDO del WHERE del.user = :user) "
			+ "AND LOWER(md.message) LIKE LOWER(CONCAT('%', :query, '%')) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> searchConversationMessages(@Param("chatRoomId") String chatRoomId, @Param("user") UserDO user, @Param("query") String query, Pageable pageable);

	/**
	 * Mailbox query: retrieves messages for a user's mailbox (ownerUserDO) with fallback to legacy rows.
	 */
	@Query("FROM MessageDO md WHERE "
			+ "((md.ownerUserDO = :senderDo AND (md.senderUserDO = :recieverDo OR md.recievedUserDO = :recieverDo) AND md.isDeleted = false) "
			+ "OR (md.ownerUserDO IS NULL AND ((md.senderUserDO = :senderDo AND md.recievedUserDO = :recieverDo AND md.isSenderDeleted = false) "
			+ "OR (md.senderUserDO = :recieverDo AND md.recievedUserDO = :senderDo AND md.isRecieverDeleted = false)))) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> findByMessageDOsByUser(@Param("senderDo") UserDO senderDo, @Param("recieverDo") UserDO recieverDo, Pageable pageRequest);

	/**
	 * Admin audit query: retrieves all messages between two users including soft-deleted messages.
	 */
	@Query("SELECT md FROM MessageDO md WHERE "
			+ "((md.senderUserDO = :senderDo AND md.recievedUserDO = :recieverDo) "
			+ "OR (md.senderUserDO = :recieverDo AND md.recievedUserDO = :senderDo)) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> findAllMessagesBetweenUsersForAdmin(@Param("senderDo") UserDO senderDo, @Param("recieverDo") UserDO recieverDo, Pageable pageRequest);

	/**
	 * Admin audit query: retrieves all messages in a conversation / chat room including soft-deleted messages.
	 */
	@Query("SELECT md FROM MessageDO md WHERE md.chatRoomId = :chatRoomId ORDER BY md.sendTime DESC")
	public Page<MessageDO> findAllMessagesByChatRoomIdForAdmin(@Param("chatRoomId") String chatRoomId, Pageable pageRequest);

	@Query("SELECT count(md) FROM MessageDO md WHERE "
			+ "((md.ownerUserDO = :senderDo AND (md.senderUserDO = :recieverDo OR md.recievedUserDO = :recieverDo) AND md.isDeleted = false) "
			+ "OR (md.ownerUserDO IS NULL AND ((md.senderUserDO = :senderDo AND md.recievedUserDO = :recieverDo AND md.isSenderDeleted = false) "
			+ "OR (md.senderUserDO = :recieverDo AND md.recievedUserDO = :senderDo AND md.isRecieverDeleted = false))))")
	public int getAllMessageCount(@Param("senderDo") UserDO senderDo, @Param("recieverDo") UserDO recieverDo);

	@Query(nativeQuery = true, value = "call chatHistoryCount(?1, ?2)")
	public int getUserCountFromAdvFilter(Long user_id, String searchText);

	@Query(nativeQuery = true, value = "call chatHistory(?1, ?2, ?3, ?4)")
	public List<Object[]> getUserListFromAdvFilter(Long user_id, String searchText, int pageNo, int pageSize);

	@Transactional
	@Modifying
	@Query("UPDATE MessageDO md SET md.isMessageRead = true WHERE (md.ownerUserDO = :recieverDO OR (md.ownerUserDO IS NULL AND md.recievedUserDO = :recieverDO)) AND md.senderUserDO = :senderUserDO")
	public void readAllMessage(@Param("recieverDO") UserDO recieverDO, @Param("senderUserDO") UserDO senderUserDO);

	@Transactional
	@Modifying
	@Query("UPDATE MessageDO md SET md.isMessageRead = true WHERE md.chatRoomId = :chatRoomId AND md.recievedUserDO = :recieverDO AND md.isMessageRead = false")
	public void markConversationMessagesAsRead(@Param("chatRoomId") String chatRoomId, @Param("recieverDO") UserDO recieverDO);

	@Query("SELECT count(md) FROM MessageDO md WHERE md.isMessageRead = false AND md.isDeleted = false AND (md.ownerUserDO = :userDO OR (md.ownerUserDO IS NULL AND md.recievedUserDO = :userDO))")
	public int getUnReadMessageCount(@Param("userDO") UserDO userDO);

	@Query("FROM MessageDO md WHERE "
			+ "((md.ownerUserDO = :owner AND md.chatRoomId = :chatRoomId AND md.isDeleted = false) "
			+ "OR (md.ownerUserDO IS NULL AND md.chatRoomId = :chatRoomId AND ((md.senderUserDO = :owner AND md.isSenderDeleted = false) OR (md.recievedUserDO = :owner AND md.isRecieverDeleted = false)))) "
			+ "ORDER BY md.sendTime DESC")
	public Page<MessageDO> getMessageListFromChatIdAndOwner(@Param("owner") UserDO owner, @Param("chatRoomId") String chatRoomId, Pageable pageRequest);

	@Query("FROM MessageDO md WHERE (md.chatRoomId in (?1)) and md.isDeleted = false order by sendTime desc")
	public Page<MessageDO> getMessageListFromChatId(String chatRoomId, Pageable pageRequest);

	@Query("FROM MessageDO md where md.mType in ('meeting', 'MEETING_CARD') and (md.senderUserDO in (:userDO) or md.recievedUserDO in (:userDO)) and md.isDeleted = false order by sendTime desc")
	public Page<MessageDO> getScheduleList(@Param("userDO") UserDO userDO, Pageable pageRequest);

	@Query("FROM MessageDO md where md.mType in ('meeting', 'MEETING_CARD') and (md.meetingScheduleStartTime >= (:meetStartTime) and "
			+ "md.meetingScheduleEndTime <= (:meetEndTime)) and (md.senderUserDO in (:userDO) "
			+ " or md.recievedUserDO in (:userDO)) and md.isDeleted = false order by sendTime desc")
	public Page<MessageDO> getScheduleList(@Param("userDO") UserDO userDO, @Param("meetStartTime") Long meetStartTime, @Param("meetEndTime") Long meetEndTime, Pageable pageRequest);

	@Transactional
	@Modifying
	@Query("Update MessageDO md set md.meetingRequestStatus = (:meetingRequestStatus) where md.messageId in (:messageId)")
	public void acceptMeetingRequest(@Param("messageId") Long messageId, @Param("meetingRequestStatus") String meetingRequestStatus);

	@Transactional
	@Modifying
	@Query("Update MessageDO md set md.liveSessionMeetingUrl = (:liveSessionMeetingUrl) where md.messageId in (:messageId)")
	public void updateMeetingUrl(@Param("messageId") Long messageId, @Param("liveSessionMeetingUrl") String liveSessionMeetingUrl);

	@Transactional
	@Modifying
	@Query("DELETE FROM MessageDO md where md.messageId in (:messageId)")
	public void deleteMeetRequest(@Param("messageId") Long messageId);
}
