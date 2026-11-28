package com.jobSifarish.user.dao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserRatingDO;

@Repository
public interface UserRatingDAO extends JpaRepository<UserRatingDO, Long> {

	@Query(nativeQuery = true, value = "select ROUND((sum(usrd.rating_value))/count(usrd.rated_for_userdo_user_id)) "
			+ "from user_ratingdo usrd where usrd.rated_for_userdo_user_id in (?1)")
	public double getOverAllRatingValue(Long userId);

	@Query("from UserRatingDO urd where urd.ratedByUserDO in (:userDO) and urd.ratedForUserDO in (:requestedUserDO)")
	public UserRatingDO findByRemarkForUser(UserDO userDO, UserDO requestedUserDO);

	@Query("from UserRatingDO urd where urd.ratedForUserDO in (:ratingTOUserDO) order by urd.createdTime desc")
	public Page<UserRatingDO> getRemarkList(UserDO ratingTOUserDO, Pageable pageRequest);

	@Query("from UserRatingDO urd where urd.ratedForUserDO in (:ratingTOUserDO)")
	public List<UserRatingDO> getRemarkListForUser(UserDO ratingTOUserDO);

	@Query("select count(urd) from UserRatingDO urd where urd.ratedForUserDO.userId in (:userId)")
	public long getGivenRatingCount(Long userId);

}
