package com.jobSifarish.payment;

import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dto.GatewayFeeReportDTO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.gateway.PaymentGateway;
import com.jobSifarish.payment.service.GatewayFeeService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GatewayFeeServiceTest {

    private static final long NOW = 1_800_000_000_000L;

    private final PaymentDAO paymentDAO = mock(PaymentDAO.class);
    private final GatewayFeeService service = new GatewayFeeService(paymentDAO);

    private static PaymentDO payment(long id, double amount, double learnerCharge, Double fee, String method, Boolean intl) {
        PaymentDO p = new PaymentDO();
        p.setPaymentId(id);
        p.setPaymentAmount(amount);
        p.setLearnerGatewayCharge(learnerCharge);
        p.setTransactionId("pay_" + id);
        p.setPaymentGateway("CASHFREE");
        p.setGatewayFeeActual(fee);
        p.setGatewayTaxActual(fee != null ? 0.0 : null);
        p.setPaymentMethod(method);
        p.setInternationalPayment(intl);
        return p;
    }

    @Test
    void apply_convertsPaiseToRupeesAndMarksChecked() {
        PaymentDO p = new PaymentDO();
        GatewayFeeService.apply(p, new PaymentGateway.GatewayCharges(2360, 360, "card", true), NOW);

        assertEquals(23.60, p.getGatewayFeeActual());
        assertEquals(3.60, p.getGatewayTaxActual());
        assertEquals("card", p.getPaymentMethod());
        assertTrue(p.getInternationalPayment());
        assertEquals(NOW, p.getGatewayFeeCheckedAt());
    }

    @Test
    void apply_withoutCharges_onlyMarksChecked() {
        PaymentDO p = new PaymentDO();
        GatewayFeeService.apply(p, null, NOW);

        assertNull(p.getGatewayFeeActual());
        assertEquals(NOW, p.getGatewayFeeCheckedAt());
    }

    // [Razorpay disabled 18 Dec 2026: the admin fee lookup was Razorpay-only; uncomment with it]
//     @Test
//     void recordMissingFees_savesFetchedFees_andLeavesFailedLookupsForTheNextRun() {
//         PaymentDO ok = payment(1, 1000, 23.6, null, null, null);
//         PaymentDO paytmPayment = payment(2, 1000, 23.6, null, null, null);
//         paytmPayment.setPaymentGateway("PAYTM");
//         PaymentDO failing = payment(3, 1000, 23.6, null, null, null);
//
//         when(paymentDAO.findPaidPaymentsWithoutFeeCheck(any(Pageable.class)))
//                 .thenReturn(List.of(ok, paytmPayment, failing));
//         when(gateway.fetchCharges("pay_1"))
//                 .thenReturn(Optional.of(new PaymentGateway.GatewayCharges(2000, 305, "upi", false)));
//         when(gateway.fetchCharges("pay_3"))
//                 .thenThrow(new IllegalStateException("timeout"));
//
//         int checked = service.recordMissingFees(NOW, 50);
//
//         assertEquals(2, checked);
//         assertEquals(20.0, ok.getGatewayFeeActual());
//         assertEquals("upi", ok.getPaymentMethod());
//         assertEquals(NOW, ok.getGatewayFeeCheckedAt());
//         assertNull(paytmPayment.getGatewayFeeActual());
//         assertEquals(NOW, paytmPayment.getGatewayFeeCheckedAt());
//         assertNull(failing.getGatewayFeeCheckedAt());
//         verify(paymentDAO).save(ok);
//         verify(paymentDAO).save(paytmPayment);
//         verify(paymentDAO, never()).save(failing);
//     }

    // [Razorpay disabled 18 Dec 2026: the admin fee lookup was Razorpay-only; uncomment with it]
//     @Test
//     void recordMissingFees_neverAsksRazorpayAboutCashfreePayments() {
//         PaymentDO cashfree = payment(4, 1000, 23.6, null, null, null);
//         cashfree.setPaymentGateway("CASHFREE");
//         cashfree.setTransactionId("1486946027836537344");
//         when(paymentDAO.findPaidPaymentsWithoutFeeCheck(any(Pageable.class))).thenReturn(List.of(cashfree));
//
//         service.recordMissingFees(NOW, 50);
//
//         verify(gateway, never()).fetchCharges(any());
//         assertNull(cashfree.getGatewayFeeActual());
//     }

    @Test
    void report_comparesCollectedWithActualFees_perMethod_andListsShortfalls() {
        when(paymentDAO.findPaidPaymentsBetween(0L, 10L)).thenReturn(List.of(
                payment(1, 1000, 23.6, 20.0, "upi", false),
                payment(2, 1000, 23.6, 35.4, "card", true),
                payment(3, 500, 11.8, 11.8, "upi", false),
                payment(4, 1000, 23.6, null, null, null)));

        GatewayFeeReportDTO report = service.report(0L, 10L);

        assertEquals(4, report.getPayments());
        assertEquals(3, report.getPaymentsWithFeeData());
        assertEquals(82.6, report.getCollectedFromLearners(), 1e-9);
        assertEquals(67.2, report.getActualGatewayFees());
        assertEquals(-8.2, report.getNetDifference(), 1e-9);
        assertEquals(1, report.getPaymentsWhereFeeExceededCharge());

        GatewayFeeReportDTO.Shortfall worst = report.getLargestShortfalls().get(0);
        assertEquals(2L, worst.paymentId());
        assertEquals("card (international)", worst.method());
        assertEquals(11.8, worst.shortfall(), 1e-9);

        GatewayFeeReportDTO.MethodLine upi = report.getByMethod().stream()
                .filter(l -> l.getMethod().equals("upi")).findFirst().orElseThrow();
        assertEquals(2, upi.getPayments());
        assertEquals(1500.0, upi.getAmountPaid());
        assertEquals(3.6, upi.getDifference(), 1e-9);
        assertEquals(2.12, upi.getActualFeePercent(), 1e-9);
    }
}
