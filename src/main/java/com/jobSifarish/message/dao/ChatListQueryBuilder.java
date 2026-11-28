package com.jobSifarish.message.dao;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.stereotype.Repository;

import com.jobSifarish.message.dao.MessageCustomDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.message.dto.UserChatDTO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;

@Repository
public class ChatListQueryBuilder implements MessageCustomDAO {

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	public List<UserChatDTO> getChatHistory(Long loggedInUserId, String searchText, int pageNo, int pageSize) {

		CriteriaBuilder cb = entityManager.getCriteriaBuilder();
		CriteriaQuery<UserChatDTO> cq = cb.createQuery(UserChatDTO.class);

		Root<UserFriendListDO> root = cq.from(UserFriendListDO.class);

		Join<UserFriendListDO, UserDO> userJoin = root.join("userDO", JoinType.INNER);

		Join<UserFriendListDO, UserDO> requestedJoin = root.join("requestedUser", JoinType.INNER);

		/*
		 * =============================== OTHER USER (SAFE CASE)
		 * ===============================
		 */

		Expression<Long> otherUserId = cb.<Long>selectCase()
				.when(cb.equal(userJoin.get("userId"), loggedInUserId), requestedJoin.get("userId"))
				.otherwise(userJoin.get("userId"));

		Expression<String> fullName = cb.<String>selectCase()
				.when(cb.equal(userJoin.get("userId"), loggedInUserId), requestedJoin.get("fullName"))
				.otherwise(userJoin.get("fullName"));

		Expression<String> email = cb.<String>selectCase()
				.when(cb.equal(userJoin.get("userId"), loggedInUserId), requestedJoin.get("emailAddress"))
				.otherwise(userJoin.get("emailAddress"));

		Expression<String> profileImage = cb.<String>selectCase()
				.when(cb.equal(userJoin.get("userId"), loggedInUserId), requestedJoin.get("profileImageUrl"))
				.otherwise(userJoin.get("profileImageUrl"));

		/*
		 * =============================== PROFESSIONAL DETAILS (CORRECT JOIN)
		 * ===============================
		 */

//		Join<UserDO, ProfessionalDO> profJoin = userJoin.join("professionalDOs", JoinType.LEFT);

//		Expression<String> designation = profJoin.get("designation");
//		Expression<String> companyName = profJoin.get("companyName");

		Subquery<Long> maxProfIdSub = cq.subquery(Long.class);
		Root<ProfessionalDO> maxProfRoot = maxProfIdSub.from(ProfessionalDO.class);

		maxProfIdSub.select(cb.max(maxProfRoot.get("professionalId")))
				.where(cb.equal(maxProfRoot.get("userDO").get("userId"), otherUserId));

		Subquery<String> designationSub = cq.subquery(String.class);
		Root<ProfessionalDO> profRoot1 = designationSub.from(ProfessionalDO.class);

		designationSub.select(profRoot1.get("designation"))
				.where(cb.and(cb.equal(profRoot1.get("userDO").get("userId"), otherUserId),
						cb.equal(profRoot1.get("professionalId"), maxProfIdSub)));

		Subquery<String> companySub = cq.subquery(String.class);
		Root<ProfessionalDO> profRoot2 = companySub.from(ProfessionalDO.class);

		companySub.select(profRoot2.get("companyName"))
				.where(cb.and(cb.equal(profRoot2.get("userDO").get("userId"), otherUserId),
						cb.equal(profRoot2.get("professionalId"), maxProfIdSub)));

		/*
		 * =============================== LAST MESSAGE TIME (SUBQUERY)
		 * ===============================
		 */

		Subquery<Long> lastMsgTimeSub = cq.subquery(Long.class);
		Root<MessageDO> msgTimeRoot = lastMsgTimeSub.from(MessageDO.class);

		lastMsgTimeSub.select(cb.max(msgTimeRoot.get("sendTime")))
				.where(cb.or(
						cb.and(cb.equal(msgTimeRoot.get("senderUserDO").get("userId"), loggedInUserId),
								cb.equal(msgTimeRoot.get("recievedUserDO").get("userId"), otherUserId)),
						cb.and(cb.equal(msgTimeRoot.get("senderUserDO").get("userId"), otherUserId),
								cb.equal(msgTimeRoot.get("recievedUserDO").get("userId"), loggedInUserId))));

		/*
		 * =============================== LAST MESSAGE TEXT (SUBQUERY)
		 * ===============================
		 */

		Subquery<String> lastMsgSub = cq.subquery(String.class);
		Root<MessageDO> msgRoot = lastMsgSub.from(MessageDO.class);

		lastMsgSub.select(
				cb.<String>selectCase()
						.when(cb.isTrue(msgRoot.get("isDeleted")), cb.literal("This message was deleted"))
						.otherwise(msgRoot.get("message"))
		)
				.where(cb.and(cb.equal(msgRoot.get("sendTime"), lastMsgTimeSub),
						cb.or(cb.and(cb.equal(msgRoot.get("senderUserDO").get("userId"), loggedInUserId),
								cb.equal(msgRoot.get("recievedUserDO").get("userId"), otherUserId)),
								cb.and(cb.equal(msgRoot.get("senderUserDO").get("userId"), otherUserId),
										cb.equal(msgRoot.get("recievedUserDO").get("userId"), loggedInUserId)))));

		/*
		 * =============================== UNREAD COUNT (SUBQUERY)
		 * ===============================
		 */

		Subquery<Long> unreadSub = cq.subquery(Long.class);
		Root<MessageDO> unreadRoot = unreadSub.from(MessageDO.class);

		unreadSub.select(cb.count(unreadRoot))
				.where(cb.and(cb.equal(unreadRoot.get("senderUserDO").get("userId"), otherUserId),
						cb.equal(unreadRoot.get("recievedUserDO").get("userId"), loggedInUserId),
						cb.isFalse(unreadRoot.get("isMessageRead"))));

		/*
		 * =============================== WHERE CONDITIONS
		 * ===============================
		 */

		List<Predicate> predicates = new ArrayList<>();

		predicates.add(cb.isTrue(root.get("isAccepted")));
		predicates.add(cb.or(cb.equal(userJoin.get("userId"), loggedInUserId),
				cb.equal(requestedJoin.get("userId"), loggedInUserId)));

		if (searchText != null && !searchText.trim().isEmpty()) {
			String like = "%" + searchText.toLowerCase() + "%";
			predicates.add(cb.or(cb.like(cb.lower(fullName), like), cb.like(cb.lower(lastMsgSub), like)));
		}

		/*
		 * =============================== SELECT DTO (MATCHES UserChatDTO)
		 * ===============================
		 */

		cq.select(cb.construct(UserChatDTO.class, otherUserId, fullName, email, profileImage, lastMsgSub,
				lastMsgTimeSub, designationSub, companySub, unreadSub));

		cq.where(cb.and(predicates.toArray(new Predicate[0])));

		TypedQuery<UserChatDTO> query = entityManager.createQuery(cq);
		query.setFirstResult(pageNo * pageSize);
		query.setMaxResults(pageSize);

		return query.getResultList();
	}

	@Override
	public long getChatHistoryCount(Long userId, String searchText) {
		CriteriaBuilder cb = entityManager.getCriteriaBuilder();
		CriteriaQuery<Long> cq = cb.createQuery(Long.class);

		Root<UserFriendListDO> root = cq.from(UserFriendListDO.class);
		Join<UserFriendListDO, UserDO> userJoin = root.join("userDO");
		Join<UserFriendListDO, UserDO> requestedJoin = root.join("requestedUser");

		Expression<Long> minUserId = cb.<Long>selectCase()
				.when(cb.lessThanOrEqualTo(userJoin.get("userId"), requestedJoin.get("userId")), userJoin.get("userId"))
				.otherwise(requestedJoin.get("userId"));

		Expression<Long> maxUserId = cb.<Long>selectCase()
				.when(cb.greaterThanOrEqualTo(userJoin.get("userId"), requestedJoin.get("userId")),
						userJoin.get("userId"))
				.otherwise(requestedJoin.get("userId"));

		cq.select(cb.countDistinct(cb.concat(minUserId.as(String.class), maxUserId.as(String.class))));

		cq.where(cb.and(cb.isTrue(root.get("isAccepted")),
				cb.or(cb.equal(userJoin.get("userId"), userId), cb.equal(requestedJoin.get("userId"), userId))));

		return entityManager.createQuery(cq).getSingleResult();
	}
}
