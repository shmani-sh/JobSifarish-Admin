package com.jobSifarish.user.dao;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;
import com.jobSifarish.user.dto.UserSearchRequest;

public class FriendListQueryBuilder {
	public static Specification<UserFriendListDO> getFriendListQuery(UserSearchRequest userRequest,
			UserDO loggedInUser) {

		return (root, query, cb) -> {

			List<Predicate> predicates = new ArrayList<>();

			/*
			 * ===================================================== BASE CONDITION (YOUR
			 * ORIGINAL QUERY) (userDO = :user OR requestedUser = :user) AND isAccepted =
			 * true =====================================================
			 */
			predicates.add(cb.or(cb.equal(root.get("userDO"), loggedInUser),
					cb.equal(root.get("requestedUser"), loggedInUser)));

			predicates.add(cb.isTrue(root.get("isAccepted")));

			/*
			 * ===================================================== OPTIONAL SEARCH (SEARCH
			 * OTHER USER NAME) =====================================================
			 */
			if (userRequest != null && userRequest.getSearchText() != null
					&& !userRequest.getSearchText().trim().isEmpty()) {

				String like = "%" + userRequest.getSearchText().toLowerCase() + "%";

				Join<UserFriendListDO, UserDO> userJoin = root.join("userDO", JoinType.INNER);

				Join<UserFriendListDO, UserDO> requestedJoin = root.join("requestedUser", JoinType.INNER);

				Predicate searchPredicate = cb.or(
						cb.and(cb.equal(userJoin, loggedInUser),
								cb.like(cb.lower(requestedJoin.get("fullName")), like)),
						cb.and(cb.equal(requestedJoin, loggedInUser),
								cb.like(cb.lower(userJoin.get("fullName")), like)));

				predicates.add(searchPredicate);
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}
}
