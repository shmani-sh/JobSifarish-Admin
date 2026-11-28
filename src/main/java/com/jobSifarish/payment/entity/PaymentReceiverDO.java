package com.jobSifarish.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.user.entity.UserDO;

@Table
@Entity
public class PaymentReceiverDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long paymentId;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO paymentTOUserDO;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO paymentByUserDO;

	private Long paymentTime;
	private double paymentAmount;
	private String transactionId;
	private String orderId;

	@OneToOne(fetch = FetchType.LAZY)
	private MessageDO messageDO;

	private String paymentStatus;

	@Column(columnDefinition = "varchar(255) default 'Under Process'")
	private String paymentRecievingStatus;

	public Long getPaymentId() {
		return paymentId;
	}

	public void setPaymentId(Long paymentId) {
		this.paymentId = paymentId;
	}

	public UserDO getPaymentTOUserDO() {
		return paymentTOUserDO;
	}

	public void setPaymentTOUserDO(UserDO paymentTOUserDO) {
		this.paymentTOUserDO = paymentTOUserDO;
	}

	public Long getPaymentTime() {
		return paymentTime;
	}

	public void setPaymentTime(Long paymentTime) {
		this.paymentTime = paymentTime;
	}

	public double getPaymentAmount() {
		return paymentAmount;
	}

	public void setPaymentAmount(double paymentAmount) {
		this.paymentAmount = paymentAmount;
	}

	public String getTransactionId() {
		return transactionId;
	}

	public void setTransactionId(String transactionId) {
		this.transactionId = transactionId;
	}

	public String getOrderId() {
		return orderId;
	}

	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}

	public MessageDO getMessageDO() {
		return messageDO;
	}

	public void setMessageDO(MessageDO messageDO) {
		this.messageDO = messageDO;
	}

	public String getPaymentStatus() {
		return paymentStatus;
	}

	public void setPaymentStatus(String paymentStatus) {
		this.paymentStatus = paymentStatus;
	}

	public String getPaymentRecievingStatus() {
		return paymentRecievingStatus;
	}

	public void setPaymentRecievingStatus(String paymentRecievingStatus) {
		this.paymentRecievingStatus = paymentRecievingStatus;
	}

	public UserDO getPaymentByUserDO() {
		return paymentByUserDO;
	}

	public void setPaymentByUserDO(UserDO paymentByUserDO) {
		this.paymentByUserDO = paymentByUserDO;
	}

	public PaymentReceiverDO() {
		super();
	}

	public PaymentReceiverDO(Long paymentId, UserDO paymentTOUserDO, UserDO paymentByUserDO, Long paymentTime,
			double paymentAmount, String transactionId, String orderId, MessageDO messageDO, String paymentStatus,
			String paymentRecievingStatus) {
		super();
		this.paymentId = paymentId;
		this.paymentTOUserDO = paymentTOUserDO;
		this.paymentByUserDO = paymentByUserDO;
		this.paymentTime = paymentTime;
		this.paymentAmount = paymentAmount;
		this.transactionId = transactionId;
		this.orderId = orderId;
		this.messageDO = messageDO;
		this.paymentStatus = paymentStatus;
		this.paymentRecievingStatus = paymentRecievingStatus;
	}

	@Override
	public String toString() {
		return "PaymentReceiverDO [paymentId=" + paymentId + ", paymentTOUserDO=" + paymentTOUserDO
				+ ", paymentByUserDO=" + paymentByUserDO + ", paymentTime=" + paymentTime + ", paymentAmount="
				+ paymentAmount + ", transactionId=" + transactionId + ", orderId=" + orderId + ", messageDO="
				+ messageDO + ", paymentStatus=" + paymentStatus + ", paymentRecievingStatus=" + paymentRecievingStatus
				+ "]";
	}


}
