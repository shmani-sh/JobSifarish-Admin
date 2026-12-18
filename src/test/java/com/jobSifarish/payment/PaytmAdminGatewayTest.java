// Paytm is not used (disabled 18 Dec 2026). Uncomment this file to restore it.
//
// package com.jobSifarish.payment;
//
// import com.jobSifarish.exception.BusinessException;
// import com.jobSifarish.payment.entity.PaymentDO;
// import com.jobSifarish.payment.gateway.PaymentGateway.GatewayPayment;
// import com.jobSifarish.payment.gateway.PaymentGateway.GatewayRefund;
// import com.jobSifarish.payment.gateway.PaytmAdminGateway;
// import com.jobSifarish.payment.gateway.PaytmChecksumUtil;
// import org.junit.jupiter.api.Test;
//
// import java.util.TreeMap;
//
// import static org.assertj.core.api.Assertions.assertThat;
// import static org.assertj.core.api.Assertions.assertThatThrownBy;
//
// class PaytmAdminGatewayTest {
//
//     @Test
//     void checksumGenerationAndVerificationRoundTrip() {
//         String key = "test_merchant_key_123456";
//         String body = "{\"mid\":\"TEST_MID\",\"orderId\":\"JS_PTM_123\"}";
//         String signature = PaytmChecksumUtil.generateSignature(body, key);
//
//         assertThat(PaytmChecksumUtil.verifySignature(body, key, signature)).isTrue();
//         assertThat(PaytmChecksumUtil.verifySignature(body + "tamper", key, signature)).isFalse();
//
//         TreeMap<String, String> params = new TreeMap<>();
//         params.put("ORDERID", "JS_PTM_123");
//         params.put("MID", "TEST_MID");
//         params.put("CHECKSUMHASH", "ignored");
//         String canonical = PaytmChecksumUtil.canonicalizeParams(params);
//         assertThat(canonical).isEqualTo("TEST_MID|JS_PTM_123");
//     }
//
//     @Test
//     void throws503WhenNotConfiguredAndMockModeDisabled() {
//         PaytmAdminGateway gw = new PaytmAdminGateway("", "", "https://securegw-stage.paytm.in", false);
//         PaymentDO payment = new PaymentDO();
//         payment.setPaymentId(1L);
//         payment.setOrderId("ORDER_PAYTM_MOCK_1");
//         payment.setPaymentAmount(500.0);
//         payment.setPaymentStatus("SUCCESS");
//
//         assertThat(gw.isConfigured()).isFalse();
//         assertThatThrownBy(() -> gw.fetchPayment(payment))
//                 .isInstanceOf(BusinessException.class)
//                 .hasMessageContaining("not configured");
//         assertThatThrownBy(() -> gw.refund(payment, 50000L, "adm-1"))
//                 .isInstanceOf(BusinessException.class)
//                 .hasMessageContaining("not configured");
//     }
//
//     @Test
//     void mockModeFetchesPaymentAndIssuesAndPollsMockRefund() {
//         PaytmAdminGateway gw = new PaytmAdminGateway("", "", "https://securegw-stage.paytm.in", true);
//         PaymentDO payment = new PaymentDO();
//         payment.setPaymentId(10L);
//         payment.setOrderId("ORDER_PAYTM_MOCK_abc");
//         payment.setTransactionId("TXN_PAYTM_MOCK_xyz");
//         payment.setPaymentAmount(1024.17);
//         payment.setRefundAmount(0.0);
//         payment.setPaymentStatus("SUCCESS");
//
//         assertThat(gw.isConfigured()).isTrue();
//         GatewayPayment live = gw.fetchPayment(payment);
//         assertThat(live.isCaptured()).isTrue();
//         assertThat(live.amountPaise()).isEqualTo(102417L);
//
//         GatewayRefund refund = gw.refund(payment, 102417L, "adm-10");
//         assertThat(refund.id()).startsWith("RFND_PAYTM_MOCK_");
//         assertThat(refund.status()).isEqualTo("initiated");
//         assertThat(refund.amountPaise()).isEqualTo(102417L);
//
//         payment.setRefundAmount(1024.17);
//         GatewayRefund polled = gw.fetchRefund(payment, refund.id());
//         assertThat(polled.isProcessed()).isTrue();
//         assertThat(polled.amountPaise()).isEqualTo(102417L);
//     }
// }
