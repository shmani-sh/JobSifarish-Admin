package com.jobSifarish.payment.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.user.entity.UserDO;

import java.util.List;
import java.util.Optional;

public interface PaymentDAO extends JpaRepository<PaymentDO, Long> {

	@Query("from PaymentDO pd where pd.paymentId in(:paymentId)")
	PaymentDO getPaymentDOById(Long paymentId);

	@Query("from PaymentDO pd where pd.paymentByUserDO = :paymentDoneByUserDO order by pd.paymentTime desc")
	Page<PaymentDO> getPaymentDoneList(@Param("paymentDoneByUserDO") UserDO paymentDoneByUserDO, Pageable pageRequest);

	@Query("from PaymentDO pd where pd.paymentReceivedUserDO = :user order by pd.paymentTime desc")
	Page<PaymentDO> getPaymentReceivedList(@Param("user") UserDO user, Pageable pageRequest);

	@Query("from PaymentDO pd order by pd.paymentTime desc")
	Page<PaymentDO> getPaymentList(Pageable pageRequest);

	List<PaymentDO> findByPaymentReceivedUserDO(UserDO user);

	List<PaymentDO> findByPaymentByUserDO(UserDO user);

	Optional<PaymentDO> findByOrderId(String orderId);

	Optional<PaymentDO> findByTransactionId(String transactionId);

	Optional<PaymentDO> findByReferenceId(String referenceId);

	@Query("from PaymentDO pd where pd.paymentReceivingStatus = 'SESSION_COMPLETED_PAYMENT_PROCESSING' " +
			"and (pd.disputeStatus is null or pd.disputeStatus = 'NONE' or pd.disputeStatus = 'RESOLVED') " +
			"and pd.expectedPayoutDate <= :currentTime")
	List<PaymentDO> findEligibleEscrowPayouts(@Param("currentTime") Long currentTime);

	@Query("from PaymentDO pd where pd.disputeStatus = 'RAISED' or pd.paymentReceivingStatus = 'DISPUTED_ON_HOLD' order by pd.paymentTime desc")
	Page<PaymentDO> findDisputedPayments(Pageable pageable);
}
