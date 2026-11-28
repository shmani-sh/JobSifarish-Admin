package com.jobSifarish.session.dto;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionUserDTO {

    private String userId;
    private String fullName;
    private String emailAddress;
    private String jobProfileName;
    private String profileImageUrl;
    private Double overAllRating;
    private String city;

    public static SessionUserDTO fromEntity(UserDO user) {
        if (user == null) {
            return null;
        }
        String profileImg = user.getProfileImageUrl();
        try {
            if (profileImg != null && !profileImg.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileImg);
                if (signed != null) {
                    profileImg = signed;
                }
            }
        } catch (Exception ignored) {
        }

        return SessionUserDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .fullName(user.getFullName())
                .emailAddress(user.getEmailAddress())
                .jobProfileName(user.getJobProfileName())
                .profileImageUrl(profileImg)
                .overAllRating(user.getOverAllRating())
                .city(user.getCity())
                .build();
    }
}
