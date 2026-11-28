package com.jobSifarish.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobSifarish.notification.entity.NotificationDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationItemDTO {

    private String notificationId;

    private Long numericNotificationId;

    private String notificationType;

    private String notificationTypeId;

    private Long numericNotificationTypeId;

    private String message;

    private Long notificationTime;

    private Boolean isRead;

    private Boolean isAccepted;

    private NotificationSenderDTO sender;

    @JsonProperty("id")
    public String getLegacyId() {
        return notificationId;
    }

    @JsonProperty("type")
    public String getLegacyType() {
        return notificationType;
    }

    @JsonProperty("sender_full_name")
    public String getLegacySenderFullName() {
        return sender != null ? sender.getFullName() : null;
    }

    @JsonProperty("notification_id")
    public String getLegacyNotificationId() {
        return notificationId;
    }

    @JsonProperty("notification_type")
    public String getLegacyNotificationType() {
        return notificationType;
    }

    @JsonProperty("notification_type_id")
    public String getLegacyNotificationTypeId() {
        return notificationTypeId;
    }

    @JsonProperty("is_notification_read")
    public Boolean getLegacyIsNotificationRead() {
        return isRead;
    }

    @JsonProperty("create_time")
    public Long getLegacyCreateTime() {
        return notificationTime;
    }

    @JsonProperty("notification_message")
    public String getLegacyNotificationMessage() {
        return message;
    }

    @JsonProperty("read_message")
    public Boolean getLegacyReadMessage() {
        return isRead;
    }

    @JsonProperty("fullName")
    public String getLegacyFullName() {
        return sender != null ? sender.getFullName() : null;
    }

    @JsonProperty("sender_id")
    public String getLegacySenderId() {
        return sender != null ? sender.getUserId() : null;
    }

    @JsonProperty("sender_email")
    public String getLegacySenderEmail() {
        return sender != null ? sender.getEmailAddress() : null;
    }

    @JsonProperty("notification_sender_profile_pic")
    public String getLegacyProfilePic() {
        return sender != null ? sender.getProfileImageUrl() : null;
    }

    @JsonProperty("cover_image_url")
    public String getLegacyCoverPic() {
        return sender != null ? sender.getCoverImageUrl() : null;
    }

    private static String encodeNotificationTypeId(String type, Long rawTypeId) {
        if (rawTypeId == null) return null;
        if (type != null) {
            String norm = type.trim().toLowerCase();
            if (norm.contains("job")) {
                return HashIdUtil.encode(HashIdUtil.IdType.JOB, rawTypeId);
            } else if (norm.contains("connect")) {
                return HashIdUtil.encode(HashIdUtil.IdType.CONNECTION, rawTypeId);
            } else if (norm.contains("session") || norm.contains("meeting")) {
                return HashIdUtil.encode(HashIdUtil.IdType.SESSION, rawTypeId);
            } else if (norm.contains("user")) {
                return HashIdUtil.encode(HashIdUtil.IdType.USER, rawTypeId);
            }
        }
        return HashIdUtil.encode(rawTypeId);
    }

    private static String formatMessageWithSender(String fullName, String rawMsg) {
        if (rawMsg == null) rawMsg = "";
        rawMsg = rawMsg.trim();
        if (fullName != null && !fullName.isBlank()) {
            String name = fullName.trim();
            if (rawMsg.toLowerCase().startsWith(name.toLowerCase())) {
                return rawMsg;
            }
            return (name + " " + rawMsg).trim();
        }
        return rawMsg;
    }

    public static NotificationItemDTO fromEntity(NotificationDO entity, UserDO sender) {
        if (entity == null) return null;
        NotificationSenderDTO senderDTO = null;
        if (sender != null) {
            senderDTO = NotificationSenderDTO.builder()
                    .userId(sender.getUserId() != null ? HashIdUtil.encodeUser(sender.getUserId()) : null)
                    .numericUserId(sender.getUserId())
                    .fullName(sender.getFullName())
                    .emailAddress(sender.getEmailAddress())
                    .profileImageUrl(sender.getProfileImageUrl())
                    .coverImageUrl(sender.getCoverImageUrl())
                    .jobProfileName(sender.getJobProfileName())
                    .city(sender.getCity())
                    .build();
        }

        String formattedMessage = formatMessageWithSender(
                sender != null ? sender.getFullName() : null,
                entity.getMessage()
        );

        String encodedTypeId = encodeNotificationTypeId(entity.getNotificationType(), entity.getNotificationTypeId());

        return NotificationItemDTO.builder()
                .notificationId(entity.getNotificationId() != null ? HashIdUtil.encode(entity.getNotificationId()) : null)
                .numericNotificationId(entity.getNotificationId())
                .notificationType(entity.getNotificationType())
                .notificationTypeId(encodedTypeId)
                .numericNotificationTypeId(entity.getNotificationTypeId())
                .message(formattedMessage)
                .notificationTime(entity.getCreateTime())
                .isRead(entity.isNotificationRead())
                .isAccepted(null)
                .sender(senderDTO)
                .build();
    }

    public static NotificationItemDTO fromRow(Object[] row) {
        if (row == null || row.length < 12) return null;
        Long rawNotificationId = row[0] != null ? ((Number) row[0]).longValue() : null;
        String rawMessage = row[1] != null ? row[1].toString() : "";
        Long senderId = row[2] != null ? ((Number) row[2]).longValue() : null;
        String senderEmail = row[3] != null ? row[3].toString() : null;
        Long createTime = row[4] != null ? ((Number) row[4]).longValue() : null;
        String notificationType = row[5] != null ? row[5].toString() : null;
        Long rawNotificationTypeId = row[6] != null ? ((Number) row[6]).longValue() : null;
        String fullName = row[7] != null ? row[7].toString() : "";
        String profilePicUrl = row[8] != null ? row[8].toString() : null;
        String coverPicUrl = row[9] != null ? row[9].toString() : null;
        Boolean isAccepted = row[10] != null ? (Boolean.TRUE.equals(row[10]) || "1".equals(row[10].toString())) : null;
        Boolean isRead = row[11] != null && (Boolean.TRUE.equals(row[11]) || "1".equals(row[11].toString()));
        String jobProfile = (row.length > 12 && row[12] != null) ? row[12].toString() : null;
        String city = (row.length > 13 && row[13] != null) ? row[13].toString() : null;

        String formattedMessage = formatMessageWithSender(fullName, rawMessage);

        NotificationSenderDTO senderDTO = NotificationSenderDTO.builder()
                .userId(senderId != null ? HashIdUtil.encodeUser(senderId) : null)
                .numericUserId(senderId)
                .fullName(fullName)
                .emailAddress(senderEmail)
                .profileImageUrl(profilePicUrl)
                .coverImageUrl(coverPicUrl)
                .jobProfileName(jobProfile)
                .city(city)
                .build();

        String encodedTypeId = encodeNotificationTypeId(notificationType, rawNotificationTypeId);

        return NotificationItemDTO.builder()
                .notificationId(rawNotificationId != null ? HashIdUtil.encode(rawNotificationId) : null)
                .numericNotificationId(rawNotificationId)
                .notificationType(notificationType)
                .notificationTypeId(encodedTypeId)
                .numericNotificationTypeId(rawNotificationTypeId)
                .message(formattedMessage)
                .notificationTime(createTime)
                .isRead(isRead)
                .isAccepted(isAccepted)
                .sender(senderDTO)
                .build();
    }
}
