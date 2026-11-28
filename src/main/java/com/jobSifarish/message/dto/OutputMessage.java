package com.jobSifarish.message.dto;

public class OutputMessage {

	private Long senderId;
	private String senderUserName;
	private String senderName;
	private String message;
	private String time;

	public OutputMessage(Long senderId, String senderUserName, String senderName, String message, String time) {
		super();
		this.senderId = senderId;
		this.senderUserName = senderUserName;
		this.senderName = senderName;
		this.message = message;
		this.time = time;
	}

	public Long getSenderId() {
		return senderId;
	}

	public void setSenderId(Long senderId) {
		this.senderId = senderId;
	}

	public String getSenderUserName() {
		return senderUserName;
	}

	public void setSenderUserName(String senderUserName) {
		this.senderUserName = senderUserName;
	}

	public String getSenderName() {
		return senderName;
	}

	public void setSenderName(String senderName) {
		this.senderName = senderName;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public String getTime() {
		return time;
	}

	public void setTime(String time) {
		this.time = time;
	}

}
