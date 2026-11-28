package com.jobSifarish.notification.dao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.jobSifarish.notification.entity.NotificationDO;

@Repository
public interface NotificationDAO extends JpaRepository<NotificationDO, Long> {

	@Query("from NotificationDO nt where nt.notificationTypeId in (:friendListId) order by nt.createTime desc")
	public NotificationDO getNotificationDO(@Param("friendListId") Long friendListId);

	@Transactional
	@Modifying
	@Query("delete from NotificationDO nt where nt.notificationTypeId = :friendListId")
	public void deleteByNotificationTypeId(@Param("friendListId") Long friendListId);

	@Query("from NotificationDO nt where nt.notificationTypeId = :friendListId order by nt.createTime desc")
	public List<NotificationDO> findByNotificationTypeId(@Param("friendListId") Long friendListId);

	@Query("select count(nt) from NotificationDO nt where nt.notificationRecieverId = :userId and nt.isNotificationRead = false")
	public int getUnReadNotificationCount(@Param("userId") Long userId);

	@Transactional
	@Modifying
	@Query("Update NotificationDO nt set nt.isNotificationRead = true where nt.notificationRecieverId = :userId and nt.isNotificationRead = false")
	public int readAllNotification(@Param("userId") Long userId);

	@Transactional
	@Modifying
	@Query("Update NotificationDO nt set nt.isNotificationRead = true where nt.notificationId = :notificationId and nt.notificationRecieverId = :userId and nt.isNotificationRead = false")
	public int readNotificationById(@Param("notificationId") Long notificationId, @Param("userId") Long userId);

	@Query(value = "SELECT nd.notification_id, nd.message, nd.notification_sender_id, ud.email_address, " +
	               "nd.create_time, nd.notification_type, nd.notification_type_id, ud.full_name, ud.profile_image_url, " +
	               "ud.cover_image_url, ufl.is_accepted, nd.is_notification_read, ud.job_profile_name, ud.city " +
	               "FROM notificationdo nd " +
	               "LEFT JOIN userdo ud ON ud.user_id = nd.notification_sender_id " +
	               "LEFT JOIN user_friend_listdo ufl ON ufl.friend_list_id = nd.notification_type_id " +
	               "WHERE nd.notification_reciever_id = :userId ORDER BY nd.create_time DESC",
	       countQuery = "SELECT count(nd.notification_id) FROM notificationdo nd WHERE nd.notification_reciever_id = :userId",
	       nativeQuery = true)
	Page<Object[]> findNotificationsByReceiverId(@Param("userId") Long userId, Pageable pageable);

	@Query(nativeQuery = true, value = "call customQueryProcedure(:customQuery)")
	public int getNotificationCount(@Param("customQuery") String customQuery);

	@Query(nativeQuery = true, value = "call customQueryProcedure(:customQuery)")
	public List<Object[]> getNotificationList(@Param("customQuery") String customQuery);
}
