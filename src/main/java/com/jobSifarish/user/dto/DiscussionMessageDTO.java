package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.ReportDiscussionDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscussionMessageDTO {
    private String discussionId;
    private String senderUserId;
    private String senderName;
    private String senderProfileImageUrl;
    private String message;
    private Long sentTime;
    private boolean isMyMessage;

    public static DiscussionMessageDTO fromEntity(ReportDiscussionDO entity, Long currentUserId) {
        if (entity == null) return null;

        String senderId = null;
        String senderName = null;
        String senderImg = null;
        boolean myMsg = false;

        if (entity.getSenderUserDO() != null) {
            senderId = HashIdUtil.encode(entity.getSenderUserDO().getUserId());
            senderName = entity.getSenderUserDO().getFullName();
            senderImg = entity.getSenderUserDO().getProfileImageUrl();
            try {
                if (senderImg != null && !senderImg.isBlank()) {
                    String signed = AWSS3Utils.getS3DownloadUrl(senderImg);
                    if (signed != null) {
                        senderImg = signed;
                    }
                }
            } catch (Exception ignored) {
            }
            if (currentUserId != null && currentUserId.equals(entity.getSenderUserDO().getUserId())) {
                myMsg = true;
            }
        }

        return DiscussionMessageDTO.builder()
                .discussionId(HashIdUtil.encode(entity.getDiscussionId()))
                .senderUserId(senderId)
                .senderName(senderName)
                .senderProfileImageUrl(senderImg)
                .message(entity.getMessage())
                .sentTime(entity.getSentTime())
                .isMyMessage(myMsg)
                .build();
    }
}
