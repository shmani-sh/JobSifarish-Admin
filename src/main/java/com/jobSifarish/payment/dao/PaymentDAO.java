package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.dao.projection.PaymentStatusTotals;
import com.jobSifarish.payment.dao.projection.RefundTotals;
import com.jobSifarish.payment.entity.PaymentDO;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentDAO extends JpaRepository<PaymentDO, Long>, JpaSpecificationExecutor<PaymentDO> {

	/**
	 * Row lock (SELECT ... FOR UPDATE) held until the surrounding transaction ends. Every money-moving
	 * admin action loads the payment through this, so two admins / the scheduler can never act on the
	 * same payment at the same time (no double payout, no payout after refund).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
	@Query("select p from PaymentDO p where p.paymentId = :id")
	Optional<PaymentDO> findByIdForUpdate(@Param("id") Long id);

	boolean existsByPayoutTransactionId(String payoutTransactionId);

	@Override
	@EntityGraph(attributePaths = {"paymentByUserDO", "paymentReceivedUserDO"})
	Page<PaymentDO> findAll(org.springframework.data.jpa.domain.Specification<PaymentDO> spec, Pageable pageable);

	/** Unpaged list for reports and CSV export, with learner and mentor loaded in the same query. */
	@Override
	@EntityGraph(attributePaths = {"paymentByUserDO", "paymentReceivedUserDO"})
	List<PaymentDO> findAll(org.springframework.data.jpa.domain.Specification<PaymentDO> spec);

	/** Unpaged, sorted list for CSV export. */
	@Override
	@EntityGraph(attributePaths = {"paymentByUserDO", "paymentReceivedUserDO"})
	List<PaymentDO> findAll(org.springframework.data.jpa.domain.Specification<PaymentDO> spec, org.springframework.data.domain.Sort sort);

	/** Time of the first payment ever made, for "all time" charts; null when there is none. */
	@Query("select min(p.paymentTime) from PaymentDO p where p.paymentTime > 0")
	Long findFirstPaymentTime();

	@EntityGraph(attributePaths = {"paymentByUserDO", "paymentReceivedUserDO"})
	@Query(value = "select p from PaymentDO p where p.paymentReceivingStatus in ('SESSION_COMPLETED_PAYMENT_PROCESSING', 'CANCEL_COMPENSATION_PROCESSING', 'PAYOUT_FAILED', 'PAYOUT_REVERSED') " +
			"and (p.disputeStatus is null or p.disputeStatus in ('NONE', 'RESOLVED')) " +
			"and p.expectedPayoutDate is not null and p.expectedPayoutDate <= :now " +
			"and upper(p.paymentStatus) in :captured " +
			"and (p.paymentReceivedUserDO is null or not exists (select 1 from ReportUserDO r where r.reportedToUserDO = p.paymentReceivedUserDO and upper(r.status) in ('ACTIVE', 'OPEN', 'UNDER_REVIEW'))) " +
			"order by p.expectedPayoutDate asc",
			countQuery = "select count(p) from PaymentDO p where p.paymentReceivingStatus in ('SESSION_COMPLETED_PAYMENT_PROCESSING', 'CANCEL_COMPENSATION_PROCESSING', 'PAYOUT_FAILED', 'PAYOUT_REVERSED') " +
					"and (p.disputeStatus is null or p.disputeStatus in ('NONE', 'RESOLVED')) " +
					"and p.expectedPayoutDate is not null and p.expectedPayoutDate <= :now " +
					"and upper(p.paymentStatus) in :captured " +
					"and (p.paymentReceivedUserDO is null or not exists (select 1 from ReportUserDO r where r.reportedToUserDO = p.paymentReceivedUserDO and upper(r.status) in ('ACTIVE', 'OPEN', 'UNDER_REVIEW')))")
	Page<PaymentDO> findEligiblePayouts(@Param("now") Long now, @Param("captured") Collection<String> captured, Pageable pageable);

	@EntityGraph(attributePaths = {"paymentByUserDO", "paymentReceivedUserDO"})
	@Query(value = "select p from PaymentDO p where p.disputeStatus = 'RAISED' or p.paymentReceivingStatus = 'DISPUTED_ON_HOLD' order by p.paymentTime desc",
			countQuery = "select count(p) from PaymentDO p where p.disputeStatus = 'RAISED' or p.paymentReceivingStatus = 'DISPUTED_ON_HOLD'")
	Page<PaymentDO> findDisputedPayments(Pageable pageable);

	@Query("select p.paymentId from PaymentDO p where p.paymentReceivingStatus = 'REFUND_PENDING' and p.refundId is not null")
	List<Long> findPendingRefundIds();

	/**
	 * Totals per (escrow status, payment status). Commission/net fall back to the stored percentage
	 * when the per-row amount was never filled in.
	 */
	@Query("select p.paymentReceivingStatus as receivingStatus, upper(p.paymentStatus) as paymentStatus, count(p) as total, " +
			"coalesce(sum(p.paymentAmount), 0) as gross, " +
			"coalesce(sum(case when p.platformCommissionAmount > 0 then p.platformCommissionAmount " +
			"  else (case when p.sessionBaseAmount > 0 then p.sessionBaseAmount else p.paymentAmount end) * coalesce(p.platformCommissionPercentage, 10.0) / 100.0 end), 0) as commission, " +
			"coalesce(sum(case when p.netPayoutAmount > 0 then p.netPayoutAmount " +
			"  else (case when p.sessionBaseAmount > 0 then p.sessionBaseAmount else p.paymentAmount end) * (1.0 - coalesce(p.platformCommissionPercentage, 10.0) / 100.0) end), 0) as net, " +
			"coalesce(sum(coalesce(p.learnerGatewayCharge, 0)), 0) as gatewayCharges " +
			"from PaymentDO p group by p.paymentReceivingStatus, upper(p.paymentStatus)")
	List<PaymentStatusTotals> aggregateByStatus();

	/** Refund count and amount per refund state (amount falls back to the gross amount for legacy rows). */
	@Query("select p.paymentReceivingStatus as receivingStatus, count(p) as total, " +
			"coalesce(sum(coalesce(p.refundAmount, p.paymentAmount)), 0) as amount from PaymentDO p " +
			"where p.paymentReceivingStatus in ('REFUNDED_TO_LEARNER', 'REFUND_PENDING', 'REFUND_FAILED') group by p.paymentReceivingStatus")
	List<RefundTotals> refundTotals();

	List<PaymentDO> findByDisputeStatus(String disputeStatus);

	@Query("from PaymentDO pd where pd.gatewayFeeCheckedAt is null and pd.transactionId is not null " +
			"and pd.paymentAmount > 0 and upper(pd.paymentStatus) in ('SUCCESS', 'CAPTURED', 'PAID', 'COMPLETED', 'REFUND_INITIATED', 'REFUNDED') " +
			"order by pd.paymentId desc")
	List<PaymentDO> findPaidPaymentsWithoutFeeCheck(Pageable pageable);

	@Query("from PaymentDO pd where pd.transactionId is not null and pd.paymentAmount > 0 " +
			"and upper(pd.paymentStatus) in ('SUCCESS', 'CAPTURED', 'PAID', 'COMPLETED', 'REFUND_INITIATED', 'REFUNDED') " +
			"and pd.paymentTime >= :fromTime and pd.paymentTime <= :toTime order by pd.paymentTime")
	List<PaymentDO> findPaidPaymentsBetween(@Param("fromTime") Long fromTime, @Param("toTime") Long toTime);
}
