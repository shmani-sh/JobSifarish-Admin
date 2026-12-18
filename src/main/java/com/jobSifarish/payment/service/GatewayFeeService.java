package com.jobSifarish.payment.service;

import com.jobSifarish.payment.Money;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dto.GatewayFeeReportDTO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.gateway.PaymentGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reconciles gateway fees collected from learners against actual gateway charges recorded on payments.
 */
@Slf4j
@Service
public class GatewayFeeService {

    private final PaymentDAO paymentDAO;
    // [Razorpay disabled 18 Dec 2026: uncomment to restore]
    // private final PaymentGateway paymentGateway;

    public GatewayFeeService(PaymentDAO paymentDAO) {
        this.paymentDAO = paymentDAO;
    }

    /** Copies the gateway's charges onto the payment row. The caller saves it. */
    public static void apply(PaymentDO payment, PaymentGateway.GatewayCharges charges, long now) {
        if (payment == null) {
            return;
        }
        payment.setGatewayFeeCheckedAt(now);
        if (charges == null) {
            return;
        }
        payment.setGatewayFeeActual(Money.round(charges.feePaise() / 100.0));
        payment.setGatewayTaxActual(Money.round(charges.taxPaise() / 100.0));
        payment.setPaymentMethod(charges.method());
        payment.setInternationalPayment(charges.international());
    }

    // [Razorpay disabled 18 Dec 2026: this looked up Razorpay fees only (Cashfree fees are recorded by the main backend); uncomment to restore]
//     /**
//      * Looks up the fee for paid payments that do not have one yet. A temporary gateway error leaves the row
//      * for the next run.
//      */
//     @Transactional
//     public int recordMissingFees(long now, int batchSize) {
//         List<PaymentDO> missing = paymentDAO.findPaidPaymentsWithoutFeeCheck(PageRequest.of(0, batchSize));
//         int checked = 0;
//         for (PaymentDO payment : missing) {
//             try {
//                 Optional<PaymentGateway.GatewayCharges> charges = isRazorpay(payment) && paymentGateway != null
//                         ? paymentGateway.fetchCharges(payment.getTransactionId())
//                         : Optional.empty();
//                 apply(payment, charges.orElse(null), now);
//                 paymentDAO.save(payment);
//                 checked++;
//             } catch (Exception e) {
//                 log.warn("Gateway fee lookup for paymentId={} failed, will retry: {}", payment.getPaymentId(), e.getMessage());
//             }
//         }
//         return checked;
//     }

    /** Fees collected from learners vs. fees the gateway really charged, for payments made in [fromMillis, toMillis]. */
    @Transactional(readOnly = true)
    public GatewayFeeReportDTO report(long fromMillis, long toMillis) {
        List<PaymentDO> payments = paymentDAO.findPaidPaymentsBetween(fromMillis, toMillis);
        Map<String, GatewayFeeReportDTO.MethodLine> byMethod = new LinkedHashMap<>();
        List<GatewayFeeReportDTO.Shortfall> shortfalls = new ArrayList<>();
        double collected = 0;
        double actual = 0;
        double tax = 0;
        double collectedWithData = 0;
        int withData = 0;

        for (PaymentDO p : payments) {
            double charged = p.getLearnerGatewayCharge() != null ? p.getLearnerGatewayCharge() : 0.0;
            collected += charged;
            if (p.getGatewayFeeActual() == null) {
                continue;
            }
            withData++;
            collectedWithData += charged;
            actual += p.getGatewayFeeActual();
            tax += p.getGatewayTaxActual() != null ? p.getGatewayTaxActual() : 0.0;

            String method = (p.getPaymentMethod() != null ? p.getPaymentMethod() : "unknown")
                    + (Boolean.TRUE.equals(p.getInternationalPayment()) ? " (international)" : "");
            GatewayFeeReportDTO.MethodLine line = byMethod.computeIfAbsent(method, GatewayFeeReportDTO.MethodLine::new);
            line.add(p.getPaymentAmount(), charged, p.getGatewayFeeActual());

            double gap = Money.round(p.getGatewayFeeActual() - charged);
            if (gap > 0.0) {
                shortfalls.add(new GatewayFeeReportDTO.Shortfall(p.getPaymentId(), method, p.getPaymentAmount(),
                        Money.round(charged), p.getGatewayFeeActual(), gap));
            }
        }
        shortfalls.sort(Comparator.comparingDouble(GatewayFeeReportDTO.Shortfall::shortfall).reversed());

        return GatewayFeeReportDTO.builder()
                .from(fromMillis)
                .to(toMillis)
                .payments(payments.size())
                .paymentsWithFeeData(withData)
                .collectedFromLearners(Money.round(collected))
                .actualGatewayFees(Money.round(actual))
                .actualGatewayTax(Money.round(tax))
                .netDifference(Money.round(collectedWithData - actual))
                .paymentsWhereFeeExceededCharge(shortfalls.size())
                .byMethod(byMethod.values().stream().map(GatewayFeeReportDTO.MethodLine::rounded).toList())
                .largestShortfalls(shortfalls.stream().limit(20).toList())
                .build();
    }

    // [Razorpay disabled 18 Dec 2026: this looked up Razorpay fees only (Cashfree fees are recorded by the main backend); uncomment to restore]
//     private static boolean isRazorpay(PaymentDO payment) {
//         if (payment == null) {
//             return false;
//         }
//         if ("PAYTM".equalsIgnoreCase(payment.getPaymentGateway())) {
//             return false;
//         }
//         if ("CASHFREE".equalsIgnoreCase(payment.getPaymentGateway())) {
//             return false; // fees for Cashfree payments are not looked up here; never ask Razorpay about them
//         }
//         String tx = payment.getTransactionId();
//         return tx == null || !tx.startsWith("TXN_PAYTM_");
//     }
}
