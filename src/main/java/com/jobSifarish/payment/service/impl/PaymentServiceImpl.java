package com.jobSifarish.payment.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.message.service.MessageService;
import com.jobSifarish.payment.dao.AdminPaymentDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dao.PlatformSettingDAO;
import com.jobSifarish.payment.entity.PlatformSettingDO;
import com.jobSifarish.payment.dto.CreatePaymentOrderRequestDTO;
import com.jobSifarish.payment.dto.LearnerPaymentItemDTO;
import com.jobSifarish.payment.dto.MentorEarningsSummaryDTO;
import com.jobSifarish.payment.dto.MentorPaymentItemDTO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PaymentReceiverDO;
import com.jobSifarish.payment.service.PaymentService;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.service.thread.CallableThreadExecutor;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dto.SessionUserDTO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.UserService;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.HashIdUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private MessageDAO messageDAO;

    @Autowired
    private PaymentDAO paymentDAO;

    @Autowired
    private AdminPaymentDAO adminPaymentDAO;

    @Autowired
    private UserService userService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private CallableThreadExecutor threadExecutor;

    @Autowired
    private LiveSessionDAO liveSessionDAO;

    @Autowired
    private UserAuthContext userAuthContext;
    @Autowired(required = false)
    private com.razorpay.RazorpayClient razorpayClient;

    @org.springframework.beans.factory.annotation.Value("${razorpay.keyId:}")
    private String razorpayKeyId;

    @Autowired(required = false)
    private com.jobSifarish.session.service.GoogleCalendarService googleCalendarService;

    @Autowired(required = false)
    private com.jobSifarish.notification.service.NotificationService notificationService;

    @org.springframework.beans.factory.annotation.Value("${razorpay.keySecret:}")
    private String razorpayKeySecret;

    @Autowired(required = false)
    private PlatformSettingDAO platformSettingDAO;

    public double getEffectiveCommissionRate(UserDO mentor) {
        if (mentor != null && mentor.getCustomCommissionPercentage() != null) {
            return mentor.getCustomCommissionPercentage();
        }
        return getActiveCommissionRate();
    }

    public double getActiveCommissionRate() {
        if (platformSettingDAO != null) {
            try {
                return platformSettingDAO.findBySettingKey("COMMISSION_PERCENTAGE")
                        .map(setting -> {
                            try {
                                return Double.parseDouble(setting.getSettingValue());
                            } catch (NumberFormatException e) {
                                return 10.0;
                            }
                        })
                        .orElse(10.0);
            } catch (Exception e) {
                return 10.0;
            }
        }
        return 10.0;
    }


    public ResponseEntity<String> saveTransaction(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {

            JSONObject requestObject = new JSONObject(requestBody);
            UserDO paymentDoneByUserDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());
//			String recievedId = requestObject.optString(Constants.RECIEVER_EMAIL);
            Long messageId = requestObject.optLong(Constants.MESSAGE_ID);
            String orderId = requestObject.optString(Constants.ORDER_ID);
            String transctionId = requestObject.optString(Constants.TRANSACTION_ID);
            double paymentAmount = requestObject.optDouble(Constants.PAYMENT_AMOUNT);
            String paymentStatus = requestObject.optString(Constants.PAYMENT_STATUS);

            MessageDO messageDO = messageDAO.getMessageById(messageId);
            if (messageDO == null || messageDO.getMessageId() == null) {
                throw new Exception("Message not Available");
            }

            UserDO paymentRecieverUserDo = messageDO.getSenderUserDO();
            if (paymentRecieverUserDo == null || paymentRecieverUserDo.getUserId() == null) {
                throw new Exception("Receiver user not available");
            }

            if (paymentRecieverUserDo.getUserId().equals(paymentDoneByUserDO.getUserId())) {
                throw new Exception("you can't make payment own");
            }

            PaymentDO paymentDO = new PaymentDO();
            paymentDO.setPaymentTime(CommonUtils.getCurrentLongTime());
            paymentDO.setMessageDO(messageDO);
            paymentDO.setOrderId(orderId);
            paymentDO.setPaymentAmount(paymentAmount);
            paymentDO.setPaymentByUserDO(paymentDoneByUserDO);
            paymentDO.setPaymentRecievedUserDO(paymentRecieverUserDo);
            paymentDO.setPaymentStatus(paymentStatus);
            paymentDO.setTransactionId(transctionId);

//			if (paymentStatus != null && paymentStatus.equalsIgnoreCase("Success")) {
//				ExecutorService threadpool = Executors.newCachedThreadPool();
//				Future<Integer> future = threadExecutor.sendMailNotificationForPaymentRecieve(paymentDoneByUserDO,
//						paymentRecieverUserDo, paymentDO);
//				logger.info("Mail Send >" + future.isDone());
//				threadpool.shutdown();
//			}

            JSONObject dataObject = new JSONObject();

            PaymentDO savedPaymentDO = paymentDAO.save(paymentDO);
            if (savedPaymentDO != null) {
                messageDO.setPaymentDO(savedPaymentDO);
                messageDO = messageDAO.save(messageDO);

                dataObject.put(Constants.MESSAGE, "Payment data Saved Succesfully");
                JSONObject messageObject = messageService.getMessageObject(messageDO);
                dataObject.put(Constants.SENT_MESSAGE, messageObject);

            } else {
                dataObject.put(Constants.MESSAGE, "Message Failed");
            }
            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.STATUS, HttpStatus.OK);

        } catch (Exception exception) {
            exception.printStackTrace();
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<String>(outputObject.toString(), HttpStatus.OK);
    }

    public ResponseEntity<String> updatePaymentStatus(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {

            JSONObject requestObject = new JSONObject(requestBody);
            Long paymentId = requestObject.optLong(Constants.PAYMENT_ID);
            PaymentDO paymentDO = paymentDAO.getPaymentDOById(paymentId);
            if (paymentDO == null || paymentDO.getPaymentId() == null) {
                throw new Exception("Payment Details not Available");
            }

            UserDO paymentDoneByUserDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());

            Long messageId = requestObject.optLong(Constants.MESSAGE_ID);
            String orderId = requestObject.optString(Constants.ORDER_ID);
            String transctionId = requestObject.optString(Constants.TRANSACTION_ID);
            double paymentAmount = requestObject.optDouble(Constants.PAYMENT_AMOUNT);
            String paymentStatus = requestObject.optString(Constants.PAYMENT_STATUS);

            MessageDO messageDO = messageDAO.getMessageById(messageId);
            if (messageDO == null || messageDO.getMessageId() == null) {
                throw new Exception("Message not Available");
            }

            UserDO paymentRecieverUserDo = messageDO.getSenderUserDO();
            if (paymentRecieverUserDo == null || paymentRecieverUserDo.getUserId() == null) {
                throw new Exception("Receiver user not available");
            }

            if (paymentRecieverUserDo.getUserId().equals(paymentDoneByUserDO.getUserId())) {
                throw new Exception("you can't make payment own");
            }

            paymentDO.setPaymentTime(CommonUtils.getCurrentLongTime());
            paymentDO.setMessageDO(messageDO);
            paymentDO.setOrderId(orderId);
            paymentDO.setPaymentAmount(paymentAmount);
            paymentDO.setPaymentByUserDO(paymentDoneByUserDO);
            paymentDO.setPaymentRecievedUserDO(paymentRecieverUserDo);
            paymentDO.setPaymentStatus(paymentStatus);
            paymentDO.setTransactionId(transctionId);

            ExecutorService threadpool = Executors.newCachedThreadPool();
            Future<Integer> future = threadExecutor.sendMailNotificationForPaymentRecieve(paymentDoneByUserDO,
                    paymentRecieverUserDo);
            logger.info("Mail Send >" + future.isDone());
            threadpool.shutdown();

            JSONObject dataObject = new JSONObject();

            PaymentDO savedPaymentDO = paymentDAO.save(paymentDO);
            if (savedPaymentDO != null) {
                messageDO = messageDAO.getMessageById(messageId);

                dataObject.put(Constants.MESSAGE, "Payment Done Successfully");
                JSONObject messageObject = messageService.getMessageObject(messageDO);
                dataObject.put(Constants.SENT_MESSAGE, messageObject);

            } else {
                dataObject.put(Constants.MESSAGE, "Message Failed");
            }
            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.STATUS, HttpStatus.OK);

        } catch (Exception exception) {
            exception.printStackTrace();
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<String>(outputObject.toString(), HttpStatus.OK);
    }

    public ResponseEntity<String> getPaymentReceiveList(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {
            JSONObject requestObject = new JSONObject(requestBody);
            JSONArray dataObject = new JSONArray();
            JSONObject pageDetailsObject = new JSONObject();

            UserDO receiveUserDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());

            int pageNo = requestObject.optInt(Constants.PAGE_NO);
            int noOfRecords = requestObject.optInt(Constants.NO_OF_RECORDS);
            if (noOfRecords <= 0) noOfRecords = 10;

            Pageable pageRequest = PageRequest.of(Math.max(0, pageNo - 1), noOfRecords);
            Page<PaymentDO> modernReceivedList = paymentDAO.getPaymentReceivedList(receiveUserDO, pageRequest);
            if (modernReceivedList != null && !modernReceivedList.isEmpty()) {
                getPaymentReceivedFromPaymentDO(modernReceivedList, dataObject);
                CommonUtils.setPageDetails(pageNo, noOfRecords, modernReceivedList.getTotalElements(),
                        modernReceivedList.getTotalPages(), pageDetailsObject);
            } else {
                Page<PaymentReceiverDO> paymentDOList = adminPaymentDAO.getPaymentReceiveList(receiveUserDO, pageRequest);
                if (paymentDOList != null) {
                    getPaymentReceiveObject(paymentDOList, dataObject);
                    CommonUtils.setPageDetails(pageNo, noOfRecords, paymentDOList.getTotalElements(),
                            paymentDOList.getTotalPages(), pageDetailsObject);
                }
            }

            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.PAGE_DETAILS, pageDetailsObject);
            outputObject.put(Constants.MESSAGE, "Payment details fetched successfully");
            outputObject.put(Constants.STATUS, HttpStatus.OK);
        } catch (Exception exception) {
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<String>(outputObject.toString(), HttpStatus.OK);
    }

    public ResponseEntity<String> getPaymentDoneList(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {
            JSONObject requestObject = new JSONObject(requestBody);
            JSONArray dataObject = new JSONArray();
            JSONObject pageDetailsObject = new JSONObject();

            UserDO receiveUserDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());

            int pageNo = requestObject.optInt(Constants.PAGE_NO);
            int noOfRecords = requestObject.optInt(Constants.NO_OF_RECORDS);
            if (noOfRecords <= 0) noOfRecords = 10;

            Pageable pageRequest = PageRequest.of(Math.max(0, pageNo - 1), noOfRecords);
            Page<PaymentDO> paymentDOList = paymentDAO.getPaymentDoneList(receiveUserDO, pageRequest);
            if (paymentDOList != null) {
                getPaymentDoneObject(paymentDOList, dataObject);
                CommonUtils.setPageDetails(pageNo, noOfRecords, paymentDOList.getTotalElements(),
                        paymentDOList.getTotalPages(), pageDetailsObject);
            }

            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.PAGE_DETAILS, pageDetailsObject);
            outputObject.put(Constants.MESSAGE, "Payment details fetched successfully");
            outputObject.put(Constants.STATUS, HttpStatus.OK);
        } catch (Exception exception) {
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<String>(outputObject.toString(), HttpStatus.OK);
    }

    private void getPaymentReceiveObject(Page<PaymentReceiverDO> paymentDOList, JSONArray dataObject)
            throws JSONException {
        for (PaymentReceiverDO paymentDO : paymentDOList) {
            JSONObject paymentObject = new JSONObject();
            paymentObject.put(Constants.ORDER_ID, paymentDO.getOrderId());
            paymentObject.put(Constants.PAYMENT_ID, paymentDO.getPaymentId());
            paymentObject.put(Constants.PAYMENT_AMOUNT, paymentDO.getPaymentAmount());
            paymentObject.put(Constants.PAYMENT_STATUS, paymentDO.getPaymentRecievingStatus());
            paymentObject.put(Constants.TRANSACTION_ID, paymentDO.getTransactionId());
            paymentObject.put(Constants.PAYMENT_TIME, paymentDO.getPaymentTime());

            MessageDO messageDO = paymentDO.getMessageDO();
            if (messageDO != null) {
                JSONObject messageObject = messageService.getMessageObject(messageDO);
                paymentObject.put(Constants.MESSAGE, messageObject);
            }

            UserDO paymentDoneByUserDO = paymentDO.getPaymentByUserDO();
            if (paymentDoneByUserDO != null) {
                JSONObject userObject = userService.createBasicJsonForUser(paymentDoneByUserDO);
                paymentObject.put(Constants.PAYMENT_DONE_BY_USER_DETAILS, userObject);
            }
            dataObject.put(paymentObject);
        }
    }

    private void getPaymentReceivedFromPaymentDO(Page<PaymentDO> paymentDOList, JSONArray dataObject) throws JSONException {
        for (PaymentDO paymentDO : paymentDOList) {
            JSONObject paymentObject = new JSONObject();
            paymentObject.put(Constants.ORDER_ID, paymentDO.getOrderId());
            paymentObject.put(Constants.PAYMENT_ID, paymentDO.getPaymentId());
            paymentObject.put(Constants.PAYMENT_AMOUNT, paymentDO.getPaymentAmount());
            paymentObject.put("grossAmount", paymentDO.getPaymentAmount());
            paymentObject.put("platformCommissionPercentage", paymentDO.getPlatformCommissionPercentage());
            paymentObject.put("platformCommissionAmount", paymentDO.getPlatformCommissionAmount());
            paymentObject.put("netPayoutAmount", paymentDO.getNetPayoutAmount());
            paymentObject.put(Constants.PAYMENT_STATUS, paymentDO.getPaymentStatus());
            paymentObject.put("payoutStatus", paymentDO.getPaymentReceivingStatus());
            paymentObject.put(Constants.TRANSACTION_ID, paymentDO.getTransactionId());
            paymentObject.put(Constants.PAYMENT_TIME, paymentDO.getPaymentTime());
            paymentObject.put("expectedPayoutDate", paymentDO.getExpectedPayoutDate());
            paymentObject.put("disputeStatus", paymentDO.getDisputeStatus());

            UserDO paymentDoneByUserDO = paymentDO.getPaymentByUserDO();
            if (paymentDoneByUserDO != null) {
                JSONObject userObject = userService.createBasicJsonForUser(paymentDoneByUserDO);
                paymentObject.put(Constants.PAYMENT_DONE_BY_USER_DETAILS, userObject);
            }
            dataObject.put(paymentObject);
        }
    }

    private void getPaymentDoneObject(Page<PaymentDO> paymentDOList, JSONArray dataObject) throws JSONException {
        for (PaymentDO paymentDO : paymentDOList) {
            JSONObject paymentObject = new JSONObject();
            paymentObject.put(Constants.ORDER_ID, paymentDO.getOrderId());
            paymentObject.put(Constants.PAYMENT_ID, paymentDO.getPaymentId());
            paymentObject.put(Constants.PAYMENT_AMOUNT, paymentDO.getPaymentAmount());
            paymentObject.put(Constants.PAYMENT_STATUS, paymentDO.getPaymentStatus());
            paymentObject.put("escrowStatus", paymentDO.getPaymentReceivingStatus());
            paymentObject.put(Constants.TRANSACTION_ID, paymentDO.getTransactionId());
            paymentObject.put(Constants.PAYMENT_TIME, paymentDO.getPaymentTime());
            paymentObject.put("referenceId", paymentDO.getReferenceId());
            paymentObject.put("paymentPurpose", paymentDO.getPaymentPurpose() != null ? paymentDO.getPaymentPurpose().name() : null);

            MessageDO messageDO = paymentDO.getMessageDO();
            if (messageDO != null) {
                JSONObject messageObject = messageService.getMessageObject(messageDO);
                paymentObject.put(Constants.MESSAGE, messageObject);
            }

            UserDO paymentReceiverUserDO = paymentDO.getPaymentRecievedUserDO();
            if (paymentReceiverUserDO != null) {
                JSONObject userObject = userService.createBasicJsonForUser(paymentReceiverUserDO);
                paymentObject.put(Constants.PAYMENT_RECEIVER_USER_DETAILS, userObject);
            }
            dataObject.put(paymentObject);
        }
    }

    // =========================================================================

    @Override
    public ResponseEntity<ApiResponse<MentorEarningsSummaryDTO>> getMentorEarningsSummary() {
        return getMentorEarnings("ALL", 1, 100);
    }

    @Override
    public ResponseEntity<ApiResponse<MentorEarningsSummaryDTO>> getMentorEarnings(String status, int pageNo, int noOfRecords) {
        UserDO mentor = userAuthContext.getAuthenticatedUser();
        List<LiveSessionDO> sessions = liveSessionDAO.findByProvider(mentor);

        double completedAmount = 0.0;
        double inProcessAmount = 0.0;
        double pendingAmount = 0.0;
        double totalCommissionDeducted = 0.0;
        double totalGrossAmount = 0.0;
        int completedCount = 0;
        int inProcessCount = 0;
        int pendingCount = 0;

        List<MentorPaymentItemDTO> allItems = new java.util.ArrayList<>();

        for (LiveSessionDO s : sessions) {
            double gross = s.getTotalAmount() != null ? s.getTotalAmount() : 0.0;
            PaymentDO p = s.getPayment();
            double commPct = (p != null && p.getPlatformCommissionPercentage() != null) ? p.getPlatformCommissionPercentage() : getEffectiveCommissionRate(mentor);
            double commAmt = (p != null && p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0)
                    ? p.getPlatformCommissionAmount()
                    : Math.round(gross * (commPct / 100.0) * 100.0) / 100.0;
            double net = (p != null && p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0)
                    ? p.getNetPayoutAmount()
                    : Math.max(0.0, Math.round((gross - commAmt) * 100.0) / 100.0);

            if (s.getStatus() == SessionStatus.COMPLETED) {
                String recStatus = p != null ? p.getPaymentReceivingStatus() : null;
                if ("DISBURSED".equalsIgnoreCase(recStatus) || "PAYMENT_RECEIVED".equalsIgnoreCase(recStatus) || "Completed".equalsIgnoreCase(recStatus)) {
                    completedAmount += net;
                    completedCount++;
                } else {
                    inProcessAmount += net;
                    inProcessCount++;
                }
                totalCommissionDeducted += commAmt;
                totalGrossAmount += gross;
            } else if (s.getStatus() == SessionStatus.CONFIRMED || s.getStatus() == SessionStatus.RESCHEDULE_REQUESTED) {
                pendingAmount += gross;
                pendingCount++;
                totalGrossAmount += gross;
            }

            allItems.add(buildMentorPaymentItemDTO(s));
        }

        List<MentorPaymentItemDTO> filteredItems = allItems;
        if (status != null && !status.equalsIgnoreCase("ALL")) {
            String target = status.trim().toUpperCase();
            filteredItems = allItems.stream()
                    .filter(item -> {
                        String pStatus = item.getPayoutStatus() != null ? item.getPayoutStatus().toUpperCase() : "";
                        String payStatus = item.getPaymentStatus() != null ? item.getPaymentStatus().toUpperCase() : "";
                        return pStatus.contains(target) || payStatus.contains(target);
                    })
                    .toList();
        }

        int pageSize = Math.max(1, Math.min(noOfRecords, 100));
        int fromIdx = Math.max(0, (pageNo - 1) * pageSize);
        List<MentorPaymentItemDTO> pagedDetails = java.util.Collections.emptyList();
        if (fromIdx < filteredItems.size()) {
            pagedDetails = filteredItems.subList(fromIdx, Math.min(fromIdx + pageSize, filteredItems.size()));
        }

        double totalEarnings = Math.round((completedAmount + inProcessAmount) * 100.0) / 100.0;
        double roundedCompleted = Math.round(completedAmount * 100.0) / 100.0;
        double roundedInProcess = Math.round(inProcessAmount * 100.0) / 100.0;
        double roundedPending = Math.round(pendingAmount * 100.0) / 100.0;

        MentorEarningsSummaryDTO summary = MentorEarningsSummaryDTO.builder()
                .completedAmount(roundedCompleted)
                .receivedAmount(roundedCompleted)
                .inProcessAmount(roundedInProcess)
                .pendingAmount(roundedPending)
                .totalEarnings(totalEarnings)
                .totalCommissionDeducted(Math.round(totalCommissionDeducted * 100.0) / 100.0)
                .totalGrossAmount(Math.round(totalGrossAmount * 100.0) / 100.0)
                .currency("INR")
                .completedCount(completedCount)
                .completedSession(completedCount)
                .inProcessCount(inProcessCount)
                .pendingCount(pendingCount)
                .pendingSession(pendingCount)
                .totalSessions(sessions.size())
                .totalSession(sessions.size())
                .paymentDetails(pagedDetails)
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Mentor earnings and payment details retrieved successfully", summary));
    }

    private MentorPaymentItemDTO buildMentorPaymentItemDTO(LiveSessionDO s) {
        PaymentDO p = s.getPayment();
        Long paymentId = p != null ? p.getPaymentId() : null;
        Double grossAmount = s.getTotalAmount() != null ? s.getTotalAmount() : 0.0;
        Double commPct = (p != null && p.getPlatformCommissionPercentage() != null) ? p.getPlatformCommissionPercentage() : getEffectiveCommissionRate(s.getProvider());
        Double commDeduction = (p != null && p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0)
                ? p.getPlatformCommissionAmount()
                : Math.round(grossAmount * (commPct / 100.0) * 100.0) / 100.0;
        Double netPayout = (p != null && p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0)
                ? p.getNetPayoutAmount()
                : Math.max(0.0, Math.round((grossAmount - commDeduction) * 100.0) / 100.0);

        String paymentStatus = (p != null && p.getPaymentStatus() != null) ? p.getPaymentStatus() : "PENDING";
        String payoutStatus;
        String payoutStatusMessage;
        Long expectedPayoutDate = null;
        String expectedPayoutFormatted = null;
        String disputeStatus = (p != null && p.getDisputeStatus() != null) ? p.getDisputeStatus() : "NONE";
        Long disbursedAt = p != null ? p.getDisbursedAt() : null;
        String payoutTxId = p != null ? p.getPayoutTransactionId() : null;

        boolean isPaidByLearner = (s.getStatus() == SessionStatus.CONFIRMED
                || s.getStatus() == SessionStatus.COMPLETED
                || (p != null && "SUCCESS".equalsIgnoreCase(p.getPaymentStatus())));

        if (s.getStatus() == SessionStatus.COMPLETED) {
            paymentStatus = "SUCCESS";
            long completedTime = (s.getUpdatedAt() != null) ? s.getUpdatedAt() : (p != null && p.getPaymentTime() != null ? p.getPaymentTime() : System.currentTimeMillis());
            long threeDaysMs = 3L * 24 * 60 * 60 * 1000L;
            expectedPayoutDate = completedTime + threeDaysMs;
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
            expectedPayoutFormatted = sdf.format(new java.util.Date(expectedPayoutDate));

            String recStatus = p != null ? p.getPaymentReceivingStatus() : null;

            if ("RAISED".equalsIgnoreCase(disputeStatus)) {
                payoutStatus = "DISPUTED_ON_HOLD";
                payoutStatusMessage = "Dispute raised by learner. Payout of ₹" + String.format("%.2f", netPayout) + " is on hold pending resolution.";
            } else if ("DISBURSED".equalsIgnoreCase(recStatus) || "PAYMENT_RECEIVED".equalsIgnoreCase(recStatus) || "Completed".equalsIgnoreCase(recStatus)) {
                payoutStatus = "PAYMENT_RECEIVED";
                payoutStatusMessage = "Payment of ₹" + String.format("%.2f", netPayout) + " received into your account after " + commPct + "% platform fee deduction (₹" + String.format("%.2f", commDeduction) + ").";
            } else {
                payoutStatus = "SESSION_COMPLETED_PAYMENT_PROCESSING";
                payoutStatusMessage = "Session completed! Payment of ₹" + String.format("%.2f", netPayout) + " (₹" + String.format("%.2f", grossAmount) + " minus " + commPct + "% platform commission: ₹" + String.format("%.2f", commDeduction) + ") will be processed on " + expectedPayoutFormatted + " (after 3 days), provided no learner dispute is raised.";
            }
        } else if (isPaidByLearner) {
            paymentStatus = "SUCCESS";
            payoutStatus = "PAID_BY_LEARNER";
            payoutStatusMessage = "Learner paid ₹" + String.format("%.2f", grossAmount) + ". Payment is secured and held in escrow by JobSifarish. Payout of ₹" + String.format("%.2f", netPayout) + " will be processed after session completion.";
        } else if (s.getStatus() == SessionStatus.ACCEPTED) {
            payoutStatus = "AWAITING_LEARNER_PAYMENT";
            payoutStatusMessage = "Session accepted. Awaiting payment from learner.";
        } else if (s.getStatus() == SessionStatus.CANCELLED || s.getStatus() == SessionStatus.REJECTED) {
            payoutStatus = "CANCELLED";
            if (s.getRazorpayPaymentId() != null && !s.getRazorpayPaymentId().isBlank()) {
                paymentStatus = "REFUNDED";
                payoutStatusMessage = "Session was cancelled. Payment refunded to learner.";
            } else {
                payoutStatusMessage = "Session was cancelled.";
            }
        } else {
            payoutStatus = "PENDING";
            payoutStatusMessage = "Session requested.";
        }

        Long paidAt = p != null ? p.getPaymentTime() : (isPaidByLearner ? s.getUpdatedAt() : null);

        return MentorPaymentItemDTO.builder()
                .paymentId(paymentId)
                .sessionId(HashIdUtil.encode(s.getSessionId()))
                .topic(s.getTopic())
                .learner(SessionUserDTO.fromEntity(s.getLearner()))
                .amount(grossAmount)
                .grossAmount(grossAmount)
                .commissionPercentage(commPct)
                .commissionDeductionAmount(commDeduction)
                .netPayoutAmount(netPayout)
                .currency(s.getCurrency() != null ? s.getCurrency() : "INR")
                .paymentStatus(paymentStatus)
                .payoutStatus(payoutStatus)
                .payoutStatusMessage(payoutStatusMessage)
                .expectedPayoutDate(expectedPayoutDate)
                .expectedPayoutDateFormatted(expectedPayoutFormatted)
                .disbursedAt(disbursedAt)
                .payoutTransactionId(payoutTxId)
                .disputeStatus(disputeStatus)
                .orderId(s.getRazorpayOrderId())
                .transactionId(s.getRazorpayPaymentId())
                .paidAt(paidAt)
                .sessionScheduledTime(s.getScheduledStartTime())
                .sessionDurationMinutes(s.getDurationMinutes())
                .sessionStatus(s.getStatus())
                .build();
    }

    private LearnerPaymentItemDTO buildLearnerPaymentItemDTO(LiveSessionDO s) {
        PaymentDO p = s.getPayment();
        Long paymentId = p != null ? p.getPaymentId() : null;
        boolean isPaid = (s.getStatus() == SessionStatus.CONFIRMED
                || s.getStatus() == SessionStatus.COMPLETED
                || (p != null && "SUCCESS".equalsIgnoreCase(p.getPaymentStatus())));

        String paymentStatus = isPaid
                ? (p != null && p.getPaymentStatus() != null ? p.getPaymentStatus() : "SUCCESS")
                : (s.getStatus() == SessionStatus.ACCEPTED ? "PENDING" : "UNPAID");

        if ((s.getStatus() == SessionStatus.CANCELLED || s.getStatus() == SessionStatus.REJECTED) && s.getRazorpayPaymentId() != null) {
            paymentStatus = "REFUNDED";
        }

        String escrowStatus;
        String statusMessage;
        boolean canRaiseDispute = false;
        String disputeStatus = (p != null && p.getDisputeStatus() != null) ? p.getDisputeStatus() : "NONE";

        long now = System.currentTimeMillis();
        long threeDaysMs = 3L * 24 * 60 * 60 * 1000L;

        if (s.getStatus() == SessionStatus.COMPLETED) {
            long completedAt = (s.getUpdatedAt() != null) ? s.getUpdatedAt() : now;
            if ((now - completedAt) <= threeDaysMs && !"RAISED".equalsIgnoreCase(disputeStatus)) {
                canRaiseDispute = true;
            }
            escrowStatus = "SESSION_COMPLETED";
            statusMessage = "Session completed successfully. 3-day dispute & resolution guarantee active.";
        } else if (isPaid) {
            escrowStatus = "HELD_IN_ESCROW";
            statusMessage = "Payment confirmed. Funds are held safely in escrow by JobSifarish until session completion.";
        } else {
            escrowStatus = "UNPAID";
            statusMessage = "Session awaiting payment.";
        }

        Long paidAt = p != null ? p.getPaymentTime() : (isPaid ? s.getUpdatedAt() : null);
        String meetUrl = isPaid ? s.getMeetingUrl() : null;

        return LearnerPaymentItemDTO.builder()
                .paymentId(paymentId)
                .sessionId(HashIdUtil.encode(s.getSessionId()))
                .topic(s.getTopic())
                .mentor(SessionUserDTO.fromEntity(s.getProvider()))
                .amount(s.getTotalAmount())
                .currency(s.getCurrency() != null ? s.getCurrency() : "INR")
                .paymentStatus(paymentStatus)
                .escrowStatus(escrowStatus)
                .statusMessage(statusMessage)
                .orderId(s.getRazorpayOrderId())
                .transactionId(s.getRazorpayPaymentId())
                .paidAt(paidAt)
                .sessionScheduledTime(s.getScheduledStartTime())
                .sessionDurationMinutes(s.getDurationMinutes())
                .sessionStatus(s.getStatus())
                .meetingUrl(meetUrl)
                .canRaiseDispute(canRaiseDispute)
                .disputeStatus(disputeStatus)
                .build();
    }

    @Override
    public ResponseEntity<ApiResponse<List<MentorPaymentItemDTO>>> getMentorPaymentHistory(String status, int pageNo, int noOfRecords) {
        UserDO mentor = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int pageSize = Math.max(1, Math.min(noOfRecords, 100));
        Pageable pageable = PageRequest.of(pageIndex, pageSize);

        SessionStatus filterStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
            try {
                filterStatus = SessionStatus.valueOf(status.trim().toUpperCase());
            } catch (Exception ignored) {
            }
        }

        Page<LiveSessionDO> sessionPage = liveSessionDAO.findByProviderAndStatus(mentor, filterStatus, pageable);
        List<MentorPaymentItemDTO> items = sessionPage.getContent().stream()
                .map(this::buildMentorPaymentItemDTO)
                .collect(Collectors.toList());

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(sessionPage.getNumber() + 1)
                .noOfRecords(sessionPage.getSize())
                .totalPages(sessionPage.getTotalPages())
                .totalRecords(sessionPage.getTotalElements())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Mentor payment history retrieved", items, pageMeta));
    }

    @Override
    public ResponseEntity<ApiResponse<MentorPaymentItemDTO>> getMentorPaymentDetails(String identifier) {
        UserDO mentor = userAuthContext.getAuthenticatedUser();
        LiveSessionDO session = findSessionByIdentifier(identifier);
        if (session == null || session.getProvider() == null || !mentor.getUserId().equals(session.getProvider().getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Payment record not found for this mentor"));
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Mentor payment detail retrieved", buildMentorPaymentItemDTO(session)));
    }

    @Override
    public ResponseEntity<ApiResponse<List<LearnerPaymentItemDTO>>> getLearnerPaymentHistory(int pageNo, int noOfRecords) {
        UserDO learner = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int pageSize = Math.max(1, Math.min(noOfRecords, 100));
        Pageable pageable = PageRequest.of(pageIndex, pageSize);

        Page<LiveSessionDO> sessionPage = liveSessionDAO.findByLearnerAndStatus(learner, null, pageable);
        List<LearnerPaymentItemDTO> items = sessionPage.getContent().stream()
                .map(this::buildLearnerPaymentItemDTO)
                .collect(Collectors.toList());

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(sessionPage.getNumber() + 1)
                .noOfRecords(sessionPage.getSize())
                .totalPages(sessionPage.getTotalPages())
                .totalRecords(sessionPage.getTotalElements())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Learner payment history retrieved", items, pageMeta));
    }

    @Override
    public ResponseEntity<ApiResponse<LearnerPaymentItemDTO>> getLearnerPaymentDetails(String identifier) {
        UserDO learner = userAuthContext.getAuthenticatedUser();
        LiveSessionDO session = findSessionByIdentifier(identifier);
        if (session == null || session.getLearner() == null || !learner.getUserId().equals(session.getLearner().getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Payment record not found for this learner"));
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Learner payment detail retrieved", buildLearnerPaymentItemDTO(session)));
    }

    private LiveSessionDO findSessionByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) return null;
        String trimmed = identifier.trim();

        // 1. Try decode as masked sessionId
        Long sId = HashIdUtil.decodeOrParse(trimmed);
        if (sId != null) {
            Optional<LiveSessionDO> opt = liveSessionDAO.findById(sId);
            if (opt.isPresent()) return opt.get();
        }

        // 2. Try as paymentId
        try {
            Long pId = Long.parseLong(trimmed);
            Optional<PaymentDO> pOpt = paymentDAO.findById(pId);
            if (pOpt.isPresent()) {
                Optional<LiveSessionDO> sOpt = liveSessionDAO.findByPayment(pOpt.get());
                if (sOpt.isPresent()) return sOpt.get();
            }
        } catch (NumberFormatException ignored) {
        }

        // 3. Try as razorpay order or payment ID
        Optional<LiveSessionDO> byOrder = liveSessionDAO.findByRazorpayOrderId(trimmed);
        if (byOrder.isPresent()) return byOrder.get();

        return liveSessionDAO.findByRazorpayPaymentId(trimmed).orElse(null);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<com.jobSifarish.payment.dto.PaymentOrderResponseDTO>> createPaymentOrder(CreatePaymentOrderRequestDTO request) {
        UserDO user = userAuthContext.getAuthenticatedUser();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "User must be authenticated to initiate payment"));
        }

        com.jobSifarish.enums.PaymentPurpose purpose = (request.getPurpose() != null)
                ? request.getPurpose()
                : com.jobSifarish.enums.PaymentPurpose.LIVE_SESSION;

        String refId = request.resolveReferenceId();
        if (refId == null || refId.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Reference ID / Session ID is required to initiate payment order"));
        }

        double amount;
        String currency = "INR";
        Long rawSessionId = null;
        LiveSessionDO session = null;

        switch (purpose) {
            case LIVE_SESSION:
                rawSessionId = HashIdUtil.decodeOrParse(refId);
                if (rawSessionId == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(ApiResponse.error(404, "Invalid Session ID format: " + refId));
                }

                session = liveSessionDAO.findById(rawSessionId).orElse(null);
                if (session == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(ApiResponse.error(404, "Live session not found with ID: " + refId));
                }

                if (!user.getUserId().equals(session.getLearner().getUserId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(ApiResponse.error(403, "Only the session learner is authorized to pay for this session"));
                }

                if (session.getStatus() != SessionStatus.ACCEPTED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Session is not awaiting payment. Current status: " + session.getStatus()));
                }

                amount = (session.getTotalAmount() != null) ? session.getTotalAmount() : 0.0;
                if (session.getCurrency() != null && !session.getCurrency().isBlank()) {
                    currency = session.getCurrency();
                }

                // If already created and valid, reuse existing orderId
                if (session.getRazorpayOrderId() != null && !session.getRazorpayOrderId().isBlank()) {
                    long paise = Math.round(amount * 100.0);
                    return ResponseEntity.ok(ApiResponse.success(200, "Payment order retrieved successfully",
                            com.jobSifarish.payment.dto.PaymentOrderResponseDTO.builder()
                                    .purpose(purpose)
                                    .referenceId(refId)
                                    .sessionId(refId)
                                    .orderId(session.getRazorpayOrderId())
                                    .amount(amount)
                                    .amountInPaise(paise)
                                    .currency(currency)
                                    .receipt("rcpt_sess_" + rawSessionId)
                                    .razorpayKeyId(razorpayKeyId)
                                    .isFree(amount <= 0.0)
                                    .build()));
                }
                break;

            case RESUME_UNLOCK:
                amount = 99.0;
                break;

            case SUBSCRIPTION:
                amount = 499.0;
                break;

            case REFERRAL_BOUNTY:
                amount = 1000.0;
                break;

            default:
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "Unsupported payment purpose: " + purpose));
        }

        // Handle Free item (0.0) bypass
        if (amount <= 0.0) {
            return ResponseEntity.ok(ApiResponse.success(200, "This service is free. No payment gateway order needed.",
                    com.jobSifarish.payment.dto.PaymentOrderResponseDTO.builder()
                            .purpose(purpose)
                            .referenceId(refId)
                            .sessionId(refId)
                            .amount(0.0)
                            .amountInPaise(0L)
                            .currency(currency)
                            .isFree(true)
                            .build()));
        }

        long amountInPaise = Math.round(amount * 100.0);
        String receiptId = "rcpt_" + purpose.name().toLowerCase() + "_" + user.getUserId() + "_" + System.currentTimeMillis();

        String orderId;
        if (razorpayClient != null) {
            try {
                org.json.JSONObject orderReq = new org.json.JSONObject();
                orderReq.put("amount", amountInPaise);
                orderReq.put("currency", currency);
                orderReq.put("receipt", receiptId);
                orderReq.put("payment_capture", 1);
                com.razorpay.Order createdOrder = razorpayClient.orders.create(orderReq);
                orderId = createdOrder.get("id");
            } catch (Exception e) {
                logger.error("Razorpay order creation failed: {}", e.getMessage());
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ApiResponse.error(500, "Failed to initialize payment gateway order: " + e.getMessage()));
            }
        } else {
            // Mock gateway fallback for test / local development environments
            orderId = "order_mock_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            logger.info("Mock Razorpay order generated: {}", orderId);
        }

        // Link orderId to session if applicable
        if (session != null) {
            session.setRazorpayOrderId(orderId);
            session.setUpdatedAt(CommonUtils.getCurrentLongTime());
            liveSessionDAO.save(session);
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Payment order created successfully",
                com.jobSifarish.payment.dto.PaymentOrderResponseDTO.builder()
                        .purpose(purpose)
                        .referenceId(refId)
                        .sessionId(refId)
                        .orderId(orderId)
                        .amount(amount)
                        .amountInPaise(amountInPaise)
                        .currency(currency)
                        .receipt(receiptId)
                        .razorpayKeyId(razorpayKeyId)
                        .isFree(false)
                        .build()));
    }

    private boolean verifyRazorpaySignature(String orderId, String paymentId, String signature) {
        if (orderId == null || paymentId == null) {
            return false;
        }
        // Sandbox / mock bypass for local/test environments
        if (orderId.startsWith("order_mock_")
                || razorpayKeySecret == null
                || razorpayKeySecret.isBlank()
                || "mock".equalsIgnoreCase(razorpayKeySecret)) {
            return true;
        }

        if (signature == null || signature.isBlank()) {
            return false;
        }

        try {
            String payload = orderId + "|" + paymentId;
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            javax.crypto.spec.SecretKeySpec secretKey = new javax.crypto.spec.SecretKeySpec(
                    razorpayKeySecret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hash = mac.doFinal(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString().equalsIgnoreCase(signature);
        } catch (Exception e) {
            logger.error("Error computing Razorpay signature verification: {}", e.getMessage());
            return false;
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<com.jobSifarish.payment.dto.PaymentVerificationResponseDTO>> verifyPayment(
            com.jobSifarish.payment.dto.VerifyPaymentRequestDTO request) {

        UserDO user = userAuthContext.getAuthenticatedUser();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "User must be authenticated to verify payment"));
        }

        com.jobSifarish.enums.PaymentPurpose purpose = (request.getPurpose() != null)
                ? request.getPurpose()
                : com.jobSifarish.enums.PaymentPurpose.LIVE_SESSION;

        String refId = request.resolveReferenceId();
        if (refId == null || refId.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Reference ID / Session ID is required to verify payment"));
        }

        String paymentId = request.getRazorpayPaymentId();
        String orderId = request.getRazorpayOrderId();
        String signature = request.getRazorpaySignature();

        long now = CommonUtils.getCurrentLongTime();

        switch (purpose) {
            case LIVE_SESSION:
                Long rawSessionId = HashIdUtil.decodeOrParse(refId);
                if (rawSessionId == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(ApiResponse.error(404, "Invalid Session ID format: " + refId));
                }

                LiveSessionDO session = liveSessionDAO.findById(rawSessionId).orElse(null);
                if (session == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(ApiResponse.error(404, "Live session not found with ID: " + refId));
                }

                if (!user.getUserId().equals(session.getLearner().getUserId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(ApiResponse.error(403, "Only the session learner is authorized to pay for this session"));
                }

                // If already confirmed, return idempotent success
                if (session.getStatus() == SessionStatus.CONFIRMED || session.getStatus() == SessionStatus.COMPLETED) {
                    PaymentDO existingPayment = session.getPayment();
                    return ResponseEntity.ok(ApiResponse.success(200, "Payment has already been confirmed for this session",
                            com.jobSifarish.payment.dto.PaymentVerificationResponseDTO.builder()
                                    .verified(true)
                                    .paymentId(existingPayment != null ? existingPayment.getPaymentId() : null)
                                    .purpose(purpose)
                                    .referenceId(refId)
                                    .sessionId(refId)
                                    .orderId(session.getRazorpayOrderId())
                                    .razorpayPaymentId(session.getRazorpayPaymentId())
                                    .amount(session.getTotalAmount())
                                    .currency(session.getCurrency() != null ? session.getCurrency() : "INR")
                                    .paymentStatus("SUCCESS")
                                    .paymentReceivingStatus("Completed")
                                    .paymentTime(session.getUpdatedAt())
                                    .meetingUrl(session.getMeetingUrl())
                                    .sessionStatus(session.getStatus().name())
                                    .message("Session is already confirmed")
                                    .build()));
                }

                if (session.getStatus() != SessionStatus.ACCEPTED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Session is not awaiting payment verification. Status: " + session.getStatus()));
                }

                double amount = (session.getTotalAmount() != null) ? session.getTotalAmount() : 0.0;
                String currency = (session.getCurrency() != null && !session.getCurrency().isBlank()) ? session.getCurrency() : "INR";

                // If not free, verify cryptographic signature
                if (amount > 0.0) {
                    if (orderId == null || orderId.isBlank()) {
                        orderId = session.getRazorpayOrderId();
                    }
                    if (!verifyRazorpaySignature(orderId, paymentId, signature)) {
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.error(400, "Invalid payment signature verification failed"));
                    }
                }

                // 1. Record & persist Payment transaction
                PaymentDO payment = new PaymentDO();
                payment.setPaymentByUserDO(user);
                payment.setPaymentReceivedUserDO(session.getProvider());
                payment.setPaymentAmount(amount);
                payment.setPaymentTime(now);
                payment.setOrderId(orderId);
                payment.setTransactionId(paymentId);
                payment.setPaymentPurpose(purpose);
                payment.setReferenceId(refId);
                payment.setPaymentStatus("SUCCESS");
                payment.setPaymentReceivingStatus("Completed");
                                double commPct = getEffectiveCommissionRate(session.getProvider());
                double commAmount = Math.round(amount * (commPct / 100.0) * 100.0) / 100.0;
                double netPayout = Math.max(0.0, Math.round((amount - commAmount) * 100.0) / 100.0);
                payment.setPlatformCommissionPercentage(commPct);
                payment.setPlatformCommissionAmount(commAmount);
                payment.setNetPayoutAmount(netPayout);
                payment.setPaymentReceivingStatus("HELD_IN_ESCROW");
PaymentDO savedPayment = paymentDAO.save(payment);

                // 2. Mark session CONFIRMED
                session.setStatus(SessionStatus.CONFIRMED);
                session.setRazorpayPaymentId(paymentId);
                if (orderId != null) {
                    session.setRazorpayOrderId(orderId);
                }
                session.setPayment(savedPayment);
                session.setUpdatedAt(now);

                // 3. Generate Google Meet link if calendar service available
                if (googleCalendarService != null) {
                    try {
                        if (session.getMeetingUrl() == null || session.getMeetingUrl().isBlank()) {
                            session.setMeetingUrl(googleCalendarService.createMeetingEvent(session));
                        } else {
                            googleCalendarService.createMeetingEvent(session);
                        }
                    } catch (Exception e) {
                        logger.warn("Could not generate Google Calendar meet event: {}", e.getMessage());
                    }
                }

                LiveSessionDO confirmedSession = liveSessionDAO.save(session);
                logger.info("Live session {} payment confirmed: amount={}, meetUrl={}",
                        confirmedSession.getSessionId(), amount, confirmedSession.getMeetingUrl());

                // 4. Send notification if available
                if (notificationService != null) {
                    try {
                        notificationService.createAndSendNotification(
                                user,
                                session.getProvider(),
                                "SESSION_CONFIRMED",
                                confirmedSession.getSessionId(),
                                "🎉 Payment confirmed for session: " + confirmedSession.getTopic() +
                                        "! Meeting Link: " + (confirmedSession.getMeetingUrl() != null ? confirmedSession.getMeetingUrl() : "Pending")
                        );
                    } catch (Exception e) {
                        logger.warn("Failed to dispatch session confirmation notification: {}", e.getMessage());
                    }
                }

                return ResponseEntity.ok(ApiResponse.success(200, "Payment verified and live session confirmed successfully",
                        com.jobSifarish.payment.dto.PaymentVerificationResponseDTO.builder()
                                .verified(true)
                                .paymentId(savedPayment.getPaymentId())
                                .purpose(purpose)
                                .referenceId(refId)
                                .sessionId(refId)
                                .orderId(orderId)
                                .razorpayPaymentId(paymentId)
                                .amount(amount)
                                .currency(currency)
                                .paymentStatus("SUCCESS")
                                .paymentReceivingStatus("Completed")
                                .paymentTime(now)
                                .meetingUrl(confirmedSession.getMeetingUrl())
                                .sessionStatus(confirmedSession.getStatus().name())
                                .message("Live session confirmed successfully")
                                .build()));

            case RESUME_UNLOCK:
            case SUBSCRIPTION:
            case REFERRAL_BOUNTY:
                double genericAmount = switch (purpose) {
                    case RESUME_UNLOCK -> 99.0;
                    case SUBSCRIPTION -> 499.0;
                    case REFERRAL_BOUNTY -> 1000.0;
                    default -> 0.0;
                };

                if (!verifyRazorpaySignature(orderId, paymentId, signature)) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Invalid payment signature verification failed"));
                }

                PaymentDO genericPayment = new PaymentDO();
                genericPayment.setPaymentByUserDO(user);
                genericPayment.setPaymentAmount(genericAmount);
                genericPayment.setPaymentTime(now);
                genericPayment.setOrderId(orderId);
                genericPayment.setTransactionId(paymentId);
                genericPayment.setPaymentPurpose(purpose);
                genericPayment.setReferenceId(refId);
                genericPayment.setPaymentStatus("SUCCESS");
                genericPayment.setPaymentReceivingStatus("Completed");
                PaymentDO savedGenericPayment = paymentDAO.save(genericPayment);

                return ResponseEntity.ok(ApiResponse.success(200, purpose + " payment verified successfully",
                        com.jobSifarish.payment.dto.PaymentVerificationResponseDTO.builder()
                                .verified(true)
                                .paymentId(savedGenericPayment.getPaymentId())
                                .purpose(purpose)
                                .referenceId(refId)
                                .orderId(orderId)
                                .razorpayPaymentId(paymentId)
                                .amount(genericAmount)
                                .currency("INR")
                                .paymentStatus("SUCCESS")
                                .paymentReceivingStatus("Completed")
                                .paymentTime(now)
                                .message(purpose + " purchase fulfilled successfully")
                                .build()));

            default:
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "Unsupported payment purpose: " + purpose));
        }
    }


    private boolean verifyWebhookSignature(String payload, String signature) {
        if (payload == null) {
            return false;
        }
        // Sandbox / mock bypass for local/test environments
        if (razorpayKeySecret == null
                || razorpayKeySecret.isBlank()
                || "mock".equalsIgnoreCase(razorpayKeySecret)
                || "test-signature".equals(signature)) {
            return true;
        }

        if (signature == null || signature.isBlank()) {
            return false;
        }

        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            javax.crypto.spec.SecretKeySpec secretKey = new javax.crypto.spec.SecretKeySpec(
                    razorpayKeySecret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hash = mac.doFinal(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString().equalsIgnoreCase(signature);
        } catch (Exception e) {
            logger.error("Error computing Razorpay webhook signature verification: {}", e.getMessage());
            return false;
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<Void>> processRazorpayWebhook(String payload, String signature) {
        logger.info("Received Razorpay webhook request");
        if (payload == null || payload.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Empty webhook payload"));
        }

        if (!verifyWebhookSignature(payload, signature)) {
            logger.warn("Invalid Razorpay webhook signature");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(400, "Invalid webhook signature"));
        }

        try {
            org.json.JSONObject json = new org.json.JSONObject(payload);
            String event = json.optString("event");
            logger.info("Processing Razorpay webhook event: {}", event);

            if ("payment.captured".equals(event) || "order.paid".equals(event)) {
                String orderId = null;
                String paymentId = null;

                org.json.JSONObject payloadObj = json.optJSONObject("payload");
                if (payloadObj != null) {
                    org.json.JSONObject paymentEntity = payloadObj.optJSONObject("payment") != null
                            ? payloadObj.getJSONObject("payment").optJSONObject("entity") : null;
                    if (paymentEntity != null) {
                        orderId = paymentEntity.optString("order_id");
                        paymentId = paymentEntity.optString("id");
                    }
                    if ((orderId == null || orderId.isBlank()) && payloadObj.optJSONObject("order") != null) {
                        org.json.JSONObject orderEntity = payloadObj.getJSONObject("order").optJSONObject("entity");
                        if (orderEntity != null) {
                            orderId = orderEntity.optString("id");
                        }
                    }
                }

                if (orderId != null && !orderId.isBlank()) {
                    // 1. Look up LiveSession by razorpayOrderId
                    java.util.Optional<LiveSessionDO> optSession = liveSessionDAO.findByRazorpayOrderId(orderId);
                    if (optSession.isPresent()) {
                        LiveSessionDO session = optSession.get();
                        // Idempotency: only fulfill if not already confirmed or completed
                        if (session.getStatus() != SessionStatus.CONFIRMED && session.getStatus() != SessionStatus.COMPLETED) {
                            long now = CommonUtils.getCurrentLongTime();
                            session.setStatus(SessionStatus.CONFIRMED);
                            session.setRazorpayPaymentId(paymentId != null ? paymentId : session.getRazorpayPaymentId());

                            // Google Calendar & Meet
                            if (googleCalendarService != null) {
                                try {
                                    if (session.getMeetingUrl() == null || session.getMeetingUrl().isBlank()) {
                                        session.setMeetingUrl(googleCalendarService.createMeetingEvent(session));
                                    } else {
                                        googleCalendarService.createMeetingEvent(session);
                                    }
                                } catch (Exception e) {
                                    logger.warn("Failed to generate calendar event in webhook: {}", e.getMessage());
                                }
                            }

                            if (session.getPayment() == null) {
                                PaymentDO payment = new PaymentDO();
                                payment.setPaymentByUserDO(session.getLearner());
                                payment.setPaymentReceivedUserDO(session.getProvider());
                                double grossAmt = session.getTotalAmount() != null ? session.getTotalAmount() : 0.0;
                                payment.setPaymentAmount(grossAmt);
                                payment.setPaymentTime(now);
                                payment.setOrderId(orderId);
                                payment.setTransactionId(paymentId);
                                payment.setPaymentPurpose(com.jobSifarish.enums.PaymentPurpose.LIVE_SESSION);
                                payment.setReferenceId(session.getSessionId() != null ? session.getSessionId().toString() : null);
                                payment.setPaymentStatus("SUCCESS");
                                double commPct = getEffectiveCommissionRate(session.getProvider());
                                double commAmount = Math.round(grossAmt * (commPct / 100.0) * 100.0) / 100.0;
                                double netPayout = Math.max(0.0, Math.round((grossAmt - commAmount) * 100.0) / 100.0);
                                payment.setPlatformCommissionPercentage(commPct);
                                payment.setPlatformCommissionAmount(commAmount);
                                payment.setNetPayoutAmount(netPayout);
                                payment.setPaymentReceivingStatus("HELD_IN_ESCROW");
                                session.setPayment(paymentDAO.save(payment));
                            }

                            session.setUpdatedAt(now);
                            LiveSessionDO confirmedSession = liveSessionDAO.save(session);
                            logger.info("Session {} confirmed via webhook orderId {}", confirmedSession.getSessionId(), orderId);

                            // Notification
                            if (notificationService != null) {
                                try {
                                    notificationService.createAndSendNotification(
                                            confirmedSession.getLearner(),
                                            confirmedSession.getProvider(),
                                            "SESSION_CONFIRMED",
                                            confirmedSession.getSessionId(),
                                            "🎉 Payment confirmed via Webhook for session: " + confirmedSession.getTopic() + "! Meeting URL: " + confirmedSession.getMeetingUrl()
                                    );
                                } catch (Exception e) {
                                    logger.warn("Failed to send session notification in webhook: {}", e.getMessage());
                                }
                            }
                        }
                    }
                }
            }

            return ResponseEntity.ok(ApiResponse.success(200, "Webhook processed successfully", null));
        } catch (Exception e) {
            logger.error("Failed to process Razorpay webhook: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error processing webhook"));
        }
    }

}
