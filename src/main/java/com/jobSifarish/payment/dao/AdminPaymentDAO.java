package com.jobSifarish.payment.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.jobSifarish.payment.entity.PaymentReceiverDO;
import com.jobSifarish.user.entity.UserDO;

public interface AdminPaymentDAO extends JpaRepository<PaymentReceiverDO, Long> {

	@Query("from PaymentReceiverDO prd where prd.paymentTOUserDO in(:receiveUserDO) order by paymentTime desc")
	public Page<PaymentReceiverDO> getPaymentReceiveList(UserDO receiveUserDO, Pageable pageRequest);

}
