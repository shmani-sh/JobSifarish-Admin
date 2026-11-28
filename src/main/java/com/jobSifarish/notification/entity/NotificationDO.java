package com.jobSifarish.notification.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

/*
 * @author Manish (15/August/2021)
 */
@Entity
@Table(name = "notificationdo", indexes = {
    @Index(name = "idx_notif_reciever_time", columnList = "notificationRecieverId, createTime"),
    @Index(name = "idx_notif_reciever_unread", columnList = "notificationRecieverId, isNotificationRead")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"senderUser", "receiverUser"})
public class NotificationDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long notificationId;

	private Long notificationSenderId;
	private String message;
	private Long notificationTypeId;
	private String notificationType;
	private Long createTime;
	private Long notificationRecieverId;

	private boolean isNotificationRead;
	private Long friendRequestId;

	// JPA Navigation Mappings (Option A: Non-breaking relationship mapping)
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "notificationSenderId", referencedColumnName = "userId", insertable = false, updatable = false)
	private UserDO senderUser;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "notificationRecieverId", referencedColumnName = "userId", insertable = false, updatable = false)
	private UserDO receiverUser;
}