package com.jobSifarish.service.thread;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.jobSifarish.notification.dao.NotificationDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.notification.entity.NotificationDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.shared.mail.Mailbody;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.CommonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class CallableThreadExecutor {

	private static final Logger logger = LoggerFactory.getLogger(CallableThreadExecutor.class);

	private ExecutorService executor = Executors.newCachedThreadPool();

	@Autowired
	private UserDAO userDAO;

	@Autowired
	private JavaMailSender emailSender;

	@Value("${mail_reply_email}")
	private String replyFromMail;

	@Autowired
	private NotificationDAO notificationDAO;

	@Autowired(required = false)
	private SimpMessagingTemplate messagingTemplate;

	public CallableThreadExecutor() {

	}

	public Future<Integer> jobPostMailNotification(JobDO jobDO, Long userId) {
		return executor.submit(() -> {
			postJobMail(jobDO, userId);
			return 1;
		});
	}

	public Future<Integer> jobApplyMailNotification(JobDO jobDO, UserDO userDO) {
		return executor.submit(() -> {
			applyJobMail(jobDO, userDO);
			return 1;
		});
	}

	public Future<Integer> connectionRequestMailNotification(UserDO userDO, UserDO recieverUserDO,
			UserFriendListDO userFriendDO) {
		return executor.submit(() -> {
			notificationOnRequestSend(userDO, recieverUserDO, userFriendDO);
			connectionRequestMail(userDO, recieverUserDO);
			return 1;
		});
	}

	public Future<Integer> connectionRequestApprovalMailNotification(UserDO userDO, UserDO recieverUserDO,
			UserFriendListDO userFriendDO) {
		return executor.submit(() -> {
			notificationOnRequestResponse(userDO, recieverUserDO, userFriendDO);
			connectionRequestApprovalMail(userDO, recieverUserDO);
			return 1;
		});
	}

	public Future<Integer> scheduleMeetingMailNotification(UserDO meetingSchedulerUserDO,
			UserDO meetingScheduleWithUserDO, MessageDO messageDO) {
		return executor.submit(() -> {
			sendNotificationOnMeetingSchedule(meetingSchedulerUserDO, meetingScheduleWithUserDO, messageDO);
			scheduleMeeting(meetingSchedulerUserDO, meetingScheduleWithUserDO, messageDO);
			return 1;
		});
	}

	public Future<Integer> sendMailNotificationForMessageMailNotification(UserDO senderUserDO, UserDO recieverUserDO,
			String message) {
		return executor.submit(() -> {
			sendMailNotificationForMessage(senderUserDO, recieverUserDO, message);
			return 1;
		});
	}

	public Future<Integer> passwordChangeMailNotification(String fullName, String sendToEmail) {
		return executor.submit(() -> {
			sendPasswordChangeMailNotification(fullName, sendToEmail);
			return 1;
		});
	}

	public Future<Integer> sendMailNotification(String subject, String sendToMail, String mailbody) {
		return executor.submit(() -> {
			sendMail(subject, sendToMail, mailbody);
			return 1;
		});
	}

	public Future<Integer> sendMailNotificationForPaymentRecieve(UserDO senderUserDO, UserDO recieverUserDO) {
		return executor.submit(() -> {
			sendMailForPaymentRecieve(senderUserDO, recieverUserDO);
			return 1;
		});
	}

	private void sendPasswordChangeMailNotification(String fullName, String sendToEmail) {

		String mailBody = Mailbody.passwordChangeMailBody(fullName);
		try {
			sendMail("Password Changed", sendToEmail, mailBody);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void scheduleMeeting(UserDO meetingSchedulerUserDO, UserDO meetingScheduleWithUserDO, MessageDO messageDO) {
		try {
			String senderName = meetingSchedulerUserDO.getFullName();
			String recievedName = meetingScheduleWithUserDO.getFullName();
			String recievedEmail = meetingScheduleWithUserDO.getEmailAddress();

			Long meetingDateValue = messageDO.getMeetingScheduleStartTime();
			Long meetingTimeValue = messageDO.getMeetingScheduleStartTime();

			Date meetingDate = new Date();

			meetingDate.setTime(meetingDateValue);
			String covertedDate = CommonUtils.getDateOrTimeInFormatOf(meetingDate, "dd/MMM/yyyy");

			meetingDate.setTime(meetingTimeValue);
			String covertedTime = CommonUtils.getDateOrTimeInFormatOf(meetingDate, "hh:mm a");
			String meetingScheduleMail = Mailbody.getMeetingScheduleMailBody(senderName, recievedName, covertedDate,
					covertedTime);

			sendMail("Meeting Invitation", recievedEmail, meetingScheduleMail);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			exception.printStackTrace();
		}
	}

	private void notificationOnRequestSend(UserDO userDO, UserDO recieverUserDO, UserFriendListDO resFriendListDO) {
		try {
			NotificationDO notificationDO = new NotificationDO();
			notificationDO.setMessage(Constants.FRIEND_REQUEST_SENT_MESSAGE);
			notificationDO.setCreateTime(CommonUtils.getCurrentLongTime());
			notificationDO.setNotificationTypeId(resFriendListDO.getFriendListId());
			notificationDO.setNotificationType(Constants.FRIEND_REQUEST_SENT);
			notificationDO.setNotificationSenderId(userDO.getUserId());
			notificationDO.setNotificationRecieverId(recieverUserDO.getUserId());

			NotificationDO saved = notificationDAO.save(notificationDO);

			// Real-time WebSocket delivery
			sendRealTimeNotification(recieverUserDO.getEmailAddress(), userDO, saved);
		} catch (Exception ex) {
			logger.error("Error creating connection request notification: {}", ex.getMessage(), ex);
		}
	}

	private void notificationOnRequestResponse(UserDO recieverUserDO, UserDO requestedUserDO,
			UserFriendListDO friendListDO) {
		try {
			NotificationDO notificationDO = new NotificationDO();
			notificationDO.setMessage(Constants.FRIEND_REQUEST_APPROVED_SENT_MESSAGE);
			notificationDO.setCreateTime(CommonUtils.getCurrentLongTime());
			notificationDO.setNotificationTypeId(friendListDO.getFriendListId());
			notificationDO.setNotificationType(Constants.FRIEND_REQUEST_ACTION);
			notificationDO.setNotificationSenderId(recieverUserDO.getUserId());
			notificationDO.setNotificationRecieverId(requestedUserDO.getUserId());

			NotificationDO saved = notificationDAO.save(notificationDO);

			// Real-time WebSocket delivery to the original requester
			sendRealTimeNotification(requestedUserDO.getEmailAddress(), recieverUserDO, saved);
		} catch (Exception ex) {
			logger.error("Error creating connection approval notification: {}", ex.getMessage(), ex);
		}
	}

	private void sendRealTimeNotification(String recipientEmail, UserDO senderUserDO, NotificationDO notificationDO) {
		if (messagingTemplate == null || recipientEmail == null || recipientEmail.isBlank()) {
			return;
		}
		try {
			String senderName = senderUserDO.getFullName() != null ? senderUserDO.getFullName() : "";
			String senderProfilePic = "";
			if (senderUserDO.getProfileImageUrl() != null) {
				try {
					senderProfilePic = AWSS3Utils.getS3DownloadUrl(senderUserDO.getProfileImageUrl());
				} catch (Exception ignored) {
				}
			}

			Map<String, Object> payload = new HashMap<>();
			payload.put(Constants.NOTIFICATION_ID, notificationDO.getNotificationId());
			payload.put(Constants.FULL_NAME, senderName);
			payload.put(Constants.SENDER_ID, senderUserDO.getUserId());
			payload.put(Constants.SENDER_EMAIL, senderUserDO.getEmailAddress());
			payload.put(Constants.NOTIFICATION_TIME, notificationDO.getCreateTime());
			payload.put(Constants.NOTIFICATION_TYPE, notificationDO.getNotificationType());
			payload.put(Constants.NOTIFICATION_TYPE_ID, notificationDO.getNotificationTypeId());
			payload.put(Constants.NOTIFICATION_MESSAGE, senderName + " " + notificationDO.getMessage());
			payload.put(Constants.NOTIFICATION_SENDER_PROFILE_PIC, senderProfilePic);
			payload.put(Constants.READ_MESSAGE, false);

			messagingTemplate.convertAndSendToUser(recipientEmail, "/queue/notifications", payload);
			logger.info("Real-time notification sent via WebSocket to {}: {}", recipientEmail, notificationDO.getNotificationType());
		} catch (Exception e) {
			logger.warn("Could not deliver real-time notification to {}: {}", recipientEmail, e.getMessage());
		}
	}

	private void connectionRequestApprovalMail(UserDO userDO, UserDO recieverUserDO) {
		try {
			String accepterName = userDO.getFullName();
			String recipientEmail = recieverUserDO.getEmailAddress();

			String connectionApprovalMail = Mailbody.getConnectionApprovalMailBody(accepterName);
			sendMail("Connection Request Accepted", recipientEmail, connectionApprovalMail);

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			logger.error("Error sending connection approval email: {}", exception.getMessage(), exception);
		}
	}

	private void connectionRequestMail(UserDO userDO, UserDO recieverUserDO) {
		try {

			String senderName = userDO.getFullName();
			String recievedName = recieverUserDO.getFullName();
			String recievedEmail = recieverUserDO.getEmailAddress();

			String connectionRequestMail = Mailbody.getConnectionRequestMailBody(senderName, recievedName);
			sendMail("Connection Request", recievedEmail, connectionRequestMail);

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			exception.printStackTrace();
		}
	}

	private void applyJobMail(JobDO jobDO, UserDO userDO) {

		try {
			UserDO postedJobUserDO = jobDO.getUserDO();

			NotificationDO notificationDO = new NotificationDO();

			notificationDO.setMessage(Constants.APPLY_POST_JOB_MESSAGE);
			notificationDO.setCreateTime(CommonUtils.getCurrentLongTime());
			notificationDO.setNotificationType(Constants.JOB_APPLY);
			notificationDO.setNotificationTypeId(jobDO.getJobId());
			notificationDO.setNotificationSenderId(userDO.getUserId());
			notificationDO.setNotificationRecieverId(jobDO.getUserDO().getUserId());

			notificationDAO.save(notificationDO);

			String jobApplyMail = Mailbody.getJobApplyMailBody(userDO);
			sendMail("Job Applied", postedJobUserDO.getEmailAddress(), jobApplyMail);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			exception.printStackTrace();
		}
	}

	public void postJobMail(JobDO discriptionDO, Long userId) {

		JSONObject outputObject = new JSONObject();

		try {
			outputObject.put(Constants.MESSAGE, "Job Posted Mail send Succesfully");
			generateNotificationForPostJob(userId, discriptionDO);

			outputObject.put(Constants.STATUS, HttpStatus.OK);

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			exception.printStackTrace();
		}
	}

	private void generateNotificationForPostJob(Long userId, JobDO jobDO) throws Exception {

		List<NotificationDO> notificationDOList = new ArrayList<NotificationDO>();
		List<Object[]> userIdList = userDAO.getFriendUserIdList(userId);

		for (Object[] userObject : userIdList) {
			NotificationDO notificationDO = new NotificationDO();

			Long connectionUserId = CommonUtils.getLongFromBigInt(userObject[0]);
			String emaillAddress = (String) userObject[1];

			notificationDO.setMessage(Constants.POST_JOB_MESSAGE);
			notificationDO.setCreateTime(CommonUtils.getCurrentLongTime());
			notificationDO.setNotificationTypeId(jobDO.getJobId());
			notificationDO.setNotificationType(Constants.JOB_POST);
			notificationDO.setNotificationSenderId(userId);
			notificationDO.setNotificationRecieverId(connectionUserId);

			String postMail = Mailbody.getPostJobMailBody(jobDO);
			sendMail("Job Post", emaillAddress, postMail);

			notificationDOList.add(notificationDO);
		}
		notificationDAO.saveAll(notificationDOList);

	}

	private void sendNotificationOnMeetingSchedule(UserDO userDO, UserDO recieverUserDO, MessageDO meetingDO) {

		NotificationDO notificationDO = new NotificationDO();

		notificationDO.setMessage(Constants.MEETING_REQUEST_MESSAGE);
		notificationDO.setCreateTime(CommonUtils.getCurrentLongTime());
		notificationDO.setNotificationSenderId(userDO.getUserId());
		notificationDO.setNotificationRecieverId(recieverUserDO.getUserId());
		notificationDO.setNotificationTypeId(meetingDO.getMessageId());
		notificationDO.setNotificationType(Constants.METTING_SCHEDULED);

		notificationDAO.save(notificationDO);
	}

	private void sendMailNotificationForMessage(UserDO senderUserDO, UserDO recieverUserDO, String message) {
		try {
			String senderName = senderUserDO.getFullName();
			String senderEmailAddress = senderUserDO.getEmailAddress();
			String recieverName = recieverUserDO.getFullName();
			String recieverEmailAddress = recieverUserDO.getEmailAddress();

			String notificationMail = Mailbody.generateNotificationMail(senderName, senderEmailAddress, recieverName,
					recieverEmailAddress, message);

			sendMail("Message Notification", recieverEmailAddress, notificationMail);

		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void sendMailForPaymentRecieve(UserDO senderUserDO, UserDO recieverUserDO) {
		try {
//			String senderName = senderUserDO.getFullName();
//			String senderEmailAddress = senderUserDO.getEmailAddress();
//			String recieverName = recieverUserDO.getFullName();
//			String recieverEmailAddress = recieverUserDO.getEmailAddress();
//
//			String notificationMail = Mailbody.generateNotificationMailForPaymentRecieve(senderName, senderEmailAddress,
//					recieverName, recieverEmailAddress, message);
//
//			sendMail("Message Notification", recieverEmailAddress, notificationMail);

		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public void sendMail(String subject, String sendTOEmail, String mailBody) throws Exception {
		MimeMessage message = emailSender.createMimeMessage();
		MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

		helper.setFrom(replyFromMail);
		helper.setTo(sendTOEmail);
		helper.setSubject(subject);
		helper.setText(mailBody, true);

		emailSender.send(message);
	}

}
