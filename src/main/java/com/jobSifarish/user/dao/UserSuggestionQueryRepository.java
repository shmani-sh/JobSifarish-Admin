package com.jobSifarish.user.dao;

import java.util.List;

public interface UserSuggestionQueryRepository {

    List<Object[]> getUserListFromAdvFilter(Long userId, String fullName, String location, String skillList,
                                            String companyName, Boolean availableForSession,
                                            Boolean isVerifiedForLiveSession, String ratingValue,
                                            int pageNo, int pageSize);

    int getUserCountFromAdvFilter(Long userId, String fullName, String location, String skillList,
                                  String companyName, Boolean availableForSession,
                                  Boolean isVerifiedForLiveSession, String ratingValue);
}
