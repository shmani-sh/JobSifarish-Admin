package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.UserBlockDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlockedUserDTO {
    private String userId;
    private String fullName;
    private String jobProfileName;
    private String profileImageUrl;
    private String reason;
    private Long blockedAt;

    public static BlockedUserDTO fromEntity(UserBlockDO blockDO) {
        if (blockDO == null || blockDO.getBlockedUser() == null) return null;

        UserDO blocked = blockDO.getBlockedUser();
        String profileImg = blocked.getProfileImageUrl();
        try {
            if (profileImg != null && !profileImg.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileImg);
                if (signed != null) {
                    profileImg = signed;
                }
            }
        } catch (Exception ignored) {
        }

        return BlockedUserDTO.builder()
                .userId(HashIdUtil.encodeUser(blocked.getUserId()))
                .fullName(blocked.getFullName())
                .jobProfileName(blocked.getJobProfileName())
                .profileImageUrl(profileImg)
                .reason(blockDO.getReason())
                .blockedAt(blockDO.getCreatedAt())
                .build();
    }
}
