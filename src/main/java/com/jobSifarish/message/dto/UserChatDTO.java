package com.jobSifarish.message.dto;

public class UserChatDTO {

	private Long userId;
	private String fullName;
	private String emailAddress;
	private String profileImageUrl;
	private String lastMessage;
	private Long lastMessageTime;
	private String designation;
	private String companyName;
	private Long unreadCount;

	public UserChatDTO() {
		super();
	}

	public UserChatDTO(Long userId, String fullName, String emailAddress, String profileImageUrl, String lastMessage,
			Long lastMessageTime, String designation, String companyName, Long unreadCount) {
		super();
		this.userId = userId;
		this.fullName = fullName;
		this.emailAddress = emailAddress;
		this.profileImageUrl = profileImageUrl;
		this.lastMessage = lastMessage;
		this.lastMessageTime = lastMessageTime;
		this.designation = designation;
		this.companyName = companyName;
		this.unreadCount = unreadCount;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String fullName) {
		this.fullName = fullName;
	}

	public String getEmailAddress() {
		return emailAddress;
	}

	public void setEmailAddress(String emailAddress) {
		this.emailAddress = emailAddress;
	}

	public String getProfileImageUrl() {
		return profileImageUrl;
	}

	public void setProfileImageUrl(String profileImageUrl) {
		this.profileImageUrl = profileImageUrl;
	}

	public String getLastMessage() {
		return lastMessage;
	}

	public void setLastMessage(String lastMessage) {
		this.lastMessage = lastMessage;
	}

	public Long getLastMessageTime() {
		return lastMessageTime;
	}

	public void setLastMessageTime(Long lastMessageTime) {
		this.lastMessageTime = lastMessageTime;
	}

	public String getDesignation() {
		return designation;
	}

	public void setDesignation(String designation) {
		this.designation = designation;
	}

	public String getCompanyName() {
		return companyName;
	}

	public void setCompanyName(String companyName) {
		this.companyName = companyName;
	}

	public Long getUnreadCount() {
		return unreadCount;
	}

	public void setUnreadCount(Long unreadCount) {
		this.unreadCount = unreadCount;
	}

}
