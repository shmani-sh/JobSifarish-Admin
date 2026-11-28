package com.jobSifarish.user.entity;

import com.jobSifarish.enums.ConnectionStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_friend_listdo", indexes = {
		@Index(name = "idx_user_accepted", columnList = "userdo_user_id, is_accepted"),
		@Index(name = "idx_req_user_accepted", columnList = "requested_user_user_id, is_accepted"),
		@Index(name = "idx_connected_at", columnList = "connectedAt"),
		@Index(name = "idx_created_at", columnList = "createdAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"requestedUser", "userDO"})
public class UserFriendListDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long friendListId;

	@Column(name = "is_accepted")
	private boolean isAccepted;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO requestedUser; // Recipient of connection request

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO; // Sender of connection request

	@Column(length = 300)
	private String connectionNote; // Optional personalized message

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 20)
	@Builder.Default
	private ConnectionStatus status = ConnectionStatus.PENDING;

	private Long createdAt;   // Timestamp when request was sent
	private Long connectedAt; // Timestamp when connection was accepted
}
