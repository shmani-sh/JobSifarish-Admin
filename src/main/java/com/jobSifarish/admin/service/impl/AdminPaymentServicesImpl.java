package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.service.AdminPaymentServices;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.message.service.MessageService;
import com.jobSifarish.notification.service.NotificationService;
import com.jobSifarish.payment.dao.AdminPaymentDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dao.PlatformSettingDAO;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PaymentReceiverDO;
import com.jobSifarish.payment.entity.PlatformSettingDO;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.session.dao.LiveSessionDAO;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class AdminPaymentServicesImpl implements AdminPaymentServices {

    private static final Logger log = LoggerFactory.getLogger(AdminPaymentServicesImpl.class);

    public static final String COMMISSION_PERCENTAGE_KEY = "COMMISSION_PERCENTAGE";
    public static final double DEFAULT_COMMISSION_PERCENTAGE = 10.0;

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

    @Autowired(required = false)
    private PlatformSettingDAO platformSettingDAO;

    @Autowired(required = false)
    private UserAuthContext userAuthContext;

    @Autowired(required = false)
    private LiveSessionDAO liveSessionDAO;

    @Autowired(required = false)
    private NotificationService notificationService;

    @Autowired(required = false)
    private UserDAO userDAO;

//	@Autowired
//	private CallableThreadExecutor threadExecutor;

    public ResponseEntity<String> getPaymentList(String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {
            JSONObject requestObject = new JSONObject(requestBody);
            JSONArray dataObject = new JSONArray();
            JSONObject pageDetailsObject = new JSONObject();

            int pageNo = requestObject.optInt(Constants.PAGE_NO);
            int noOfRecords = requestObject.optInt(Constants.NO_OF_RECORDS);

            Pageable pageRequest = PageRequest.of(pageNo, noOfRecords);
            Page<PaymentDO> paymentDOList = paymentDAO.getPaymentList(pageRequest);
            if (paymentDOList != null) {
                getPaymentObject(paymentDOList, dataObject);
                CommonUtils.setPageDetails(pageNo, noOfRecords, paymentDOList.getTotalElements(),
                        paymentDOList.getTotalPages(), pageDetailsObject);
            }

            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.PAGE_DETAILS, pageDetailsObject);
            outputObject.put(Constants.MESSAGE, "Jobs Details fetched succesfully");
            outputObject.put(Constants.STATUS, HttpStatus.OK);
        } catch (Exception exception) {
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<String>(outputObject.toString(), HttpStatus.OK);
    }

    public ResponseEntity<String> saveTransaction(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {

            JSONObject requestObject = new JSONObject(requestBody);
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
                throw new Exception("Reciever user not available");
            }

            UserDO paymentByUserDo = messageDO.getRecievedUserDO();
            if (paymentByUserDo == null || paymentByUserDo.getUserId() == null) {
                throw new Exception("Sender user not available");
            }

            PaymentReceiverDO paymentDO = new PaymentReceiverDO();
            paymentDO.setPaymentTime(CommonUtils.getCurrentLongTime());
            paymentDO.setMessageDO(messageDO);
            paymentDO.setOrderId(orderId);
            paymentDO.setPaymentAmount(paymentAmount);
            paymentDO.setPaymentByUserDO(paymentByUserDo);
            paymentDO.setPaymentTOUserDO(paymentRecieverUserDo);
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

            PaymentReceiverDO savedPaymentDO = adminPaymentDAO.save(paymentDO);
            if (savedPaymentDO != null) {
                messageDO.setPaymentReceiverDO(savedPaymentDO);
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

    private void getPaymentObject(Page<PaymentDO> paymentDOList, JSONArray dataObject) throws JSONException {
        for (PaymentDO paymentDO : paymentDOList) {
            JSONObject paymentObject = new JSONObject();
            paymentObject.put(Constants.ORDER_ID, paymentDO.getOrderId());
            paymentObject.put(Constants.PAYMENT_ID, paymentDO.getPaymentId());
            paymentObject.put(Constants.PAYMENT_AMOUNT, paymentDO.getPaymentAmount());
            paymentObject.put(Constants.PAYMENT_STATUS, paymentDO.getPaymentStatus());
            paymentObject.put(Constants.TRANSACTION_ID, paymentDO.getTransactionId());
            paymentObject.put(Constants.PAYMENT_TIME, paymentDO.getPaymentTime());
            paymentObject.put(Constants.PAYMENT_RECEIVER_STATUS, paymentDO.getPaymentReceivingStatus());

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

            UserDO paymentRecieverByUserDO = paymentDO.getPaymentByUserDO();
            if (paymentRecieverByUserDO != null) {
                JSONObject userObject = userService.createBasicJsonForUser(paymentRecieverByUserDO);
                paymentObject.put(Constants.PAYMENT_RECEIVER_USER_DETAILS, userObject);
            }
            dataObject.put(paymentObject);
        }
    }

    public ResponseEntity<String> updateTransactionStatus(HttpServletRequest request, String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {

            JSONObject requestObject = new JSONObject(requestBody);
            Long paymentId = requestObject.optLong(Constants.PAYMENT_ID);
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
                throw new Exception("Reciever user not available");
            }

            UserDO paymentByUserDo = messageDO.getRecievedUserDO();
            if (paymentByUserDo == null || paymentByUserDo.getUserId() == null) {
                throw new Exception("Sender user not available");
            }

            PaymentReceiverDO paymentDO = new PaymentReceiverDO();
            paymentDO.setPaymentId(paymentId);
            paymentDO.setPaymentTime(CommonUtils.getCurrentLongTime());
            paymentDO.setMessageDO(messageDO);
            paymentDO.setOrderId(orderId);
            paymentDO.setPaymentAmount(paymentAmount);
            paymentDO.setPaymentByUserDO(paymentByUserDo);
            paymentDO.setPaymentTOUserDO(paymentRecieverUserDo);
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

            PaymentReceiverDO savedPaymentDO = adminPaymentDAO.save(paymentDO);
            if (savedPaymentDO != null) {
                messageDO = messageDAO.getMessageById(messageId);

                dataObject.put(Constants.MESSAGE, "Payment data updated Succesfully");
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

    @Override
    public ResponseEntity<ApiResponse<CommissionRateDTO>> getCommissionRate() {
        double rate = DEFAULT_COMMISSION_PERCENTAGE;
        String desc = "Default platform commission";
        Long updatedAt = null;
        String updatedBy = null;

        if (platformSettingDAO != null) {
            try {
                Optional<PlatformSettingDO> opt = platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY);
                if (opt.isPresent()) {
                    PlatformSettingDO setting = opt.get();
                    rate = Double.parseDouble(setting.getSettingValue());
                    desc = setting.getDescription();
                    updatedAt = setting.getUpdatedAt();
                    updatedBy = setting.getUpdatedByEmail();
                }
            } catch (Exception e) {
                log.warn("Failed to fetch commission setting from DB, using fallback: {}", e.getMessage());
            }
        }

        CommissionRateDTO dto = CommissionRateDTO.builder()
                .commissionPercentage(rate)
                .description(desc)
                .updatedAt(updatedAt)
                .updatedBy(updatedBy)
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Active platform commission rate retrieved", dto));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<CommissionRateDTO>> updateCommissionRate(CommissionRateDTO request) {
        if (request == null || request.getCommissionPercentage() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "commissionPercentage is required"));
        }

        double rate = request.getCommissionPercentage();
        if (rate < 0.0 || rate > 50.0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "commissionPercentage must be between 0.0% and 50.0%"));
        }

        rate = Math.round(rate * 100.0) / 100.0;
        String desc = request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim()
                : "Platform charge deducted from mentor session earnings";

        String userEmail = "admin@jobsifarish.com";
        if (userAuthContext != null) {
            try {
                UserDO u = userAuthContext.getAuthenticatedUser();
                if (u != null && u.getEmailAddress() != null) {
                    userEmail = u.getEmailAddress();
                }
            } catch (Exception ignored) {
            }
        }

        long now = CommonUtils.getCurrentLongTime();

        if (platformSettingDAO != null) {
            PlatformSettingDO setting = platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY)
                    .orElse(PlatformSettingDO.builder()
                            .settingKey(COMMISSION_PERCENTAGE_KEY)
                            .build());

            setting.setSettingValue(String.valueOf(rate));
            setting.setDescription(desc);
            setting.setUpdatedAt(now);
            setting.setUpdatedByEmail(userEmail);
            platformSettingDAO.save(setting);
            log.info("Platform commission rate updated to {}%", rate);
        }

        CommissionRateDTO dto = CommissionRateDTO.builder()
                .commissionPercentage(rate)
                .description(desc)
                .updatedAt(now)
                .updatedBy(userEmail)
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Platform commission rate updated successfully to " + rate + "%", dto));
    }

    private double getDefaultCommissionPercentage() {
        if (platformSettingDAO != null) {
            try {
                return platformSettingDAO.findBySettingKey(COMMISSION_PERCENTAGE_KEY)
                        .map(setting -> {
                            try {
                                return Double.parseDouble(setting.getSettingValue());
                            } catch (NumberFormatException e) {
                                return DEFAULT_COMMISSION_PERCENTAGE;
                            }
                        })
                        .orElse(DEFAULT_COMMISSION_PERCENTAGE);
            } catch (Exception e) {
                return DEFAULT_COMMISSION_PERCENTAGE;
            }
        }
        return DEFAULT_COMMISSION_PERCENTAGE;
    }

    private UserDO resolveMentorUser(String mentorUserId) {
        if (mentorUserId == null || mentorUserId.isBlank()) {
            return null;
        }
        String clean = mentorUserId.trim();
        if (clean.contains("@")) {
            return userDAO != null ? userDAO.findByEmailAddress(clean) : null;
        }
        Long id = HashIdUtil.decodeOrParse(HashIdUtil.IdType.USER, clean);
        if (id == null) {
            id = HashIdUtil.decodeOrParse(clean);
        }
        if (id != null && userDAO != null) {
            return userDAO.findById(id).orElse(null);
        }
        return null;
    }

    private MentorCommissionDTO buildMentorCommissionDTO(UserDO mentor, double defaultRate) {
        Double effective = (mentor.getCustomCommissionPercentage() != null)
                ? mentor.getCustomCommissionPercentage()
                : defaultRate;

        return MentorCommissionDTO.builder()
                .mentorUserId(HashIdUtil.encode(HashIdUtil.IdType.USER, mentor.getUserId()))
                .mentorFullName(mentor.getFullName())
                .mentorEmail(mentor.getEmailAddress())
                .commissionPercentage(effective)
                .build();
    }

    @Override
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> getMentorCommission(String mentorUserId) {
        UserDO mentor = resolveMentorUser(mentorUserId);
        if (mentor == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Mentor user not found with identifier: " + mentorUserId));
        }

        double defaultRate = getDefaultCommissionPercentage();
        MentorCommissionDTO dto = buildMentorCommissionDTO(mentor, defaultRate);
        return ResponseEntity.ok(ApiResponse.success(200, "Mentor commission details retrieved successfully", dto));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> updateMentorCommission(String mentorUserId, UpdateMentorCommissionRequestDTO request) {
        UserDO mentor = resolveMentorUser(mentorUserId);
        if (mentor == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Mentor user not found with identifier: " + mentorUserId));
        }

        Double newRate = (request != null) ? request.getCommissionPercentage() : null;
        if (newRate != null) {
            if (newRate < 0.0 || newRate > 100.0) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "commissionPercentage must be between 0.0% and 100.0%"));
            }
            newRate = Math.round(newRate * 100.0) / 100.0;
        }

        mentor.setCustomCommissionPercentage(newRate);
        if (userDAO != null) {
            mentor = userDAO.save(mentor);
        }

        log.info("Updated custom commission for mentor {} ({}) to {}", mentor.getEmailAddress(), mentor.getUserId(), newRate);

        double defaultRate = getDefaultCommissionPercentage();
        MentorCommissionDTO dto = buildMentorCommissionDTO(mentor, defaultRate);
        String msg = (newRate != null)
                ? "Mentor custom commission updated successfully to " + newRate + "%"
                : "Mentor custom commission removed; reverted to platform default of " + defaultRate + "%";

        return ResponseEntity.ok(ApiResponse.success(200, msg, dto));
    }

    @Override
    public ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentOverview() {
        double recAmt = 0.0;
        int recCount = 0;
        double procAmt = 0.0;
        int procCount = 0;
        double compAmt = 0.0;
        int compCount = 0;
        double pendAmt = 0.0;
        int pendCount = 0;

        double totalGross = 0.0;
        double totalCommission = 0.0;

        if (liveSessionDAO != null) {
            List<LiveSessionDO> allSessions = liveSessionDAO.findAll();
            for (LiveSessionDO s : allSessions) {
                PaymentDO p = s.getPayment();
                if (p == null && s.getRazorpayOrderId() != null && paymentDAO != null) {
                    p = paymentDAO.findByOrderId(s.getRazorpayOrderId()).orElse(null);
                }

                double gross = (s.getTotalAmount() != null) ? s.getTotalAmount() : (p != null ? p.getPaymentAmount() : 0.0);
                double comm = (p != null && p.getPlatformCommissionAmount() != null)
                        ? p.getPlatformCommissionAmount()
                        : Math.round(gross * 0.10 * 100.0) / 100.0;
                double net = (p != null && p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0.0)
                        ? p.getNetPayoutAmount()
                        : Math.max(0.0, gross - comm);

                if (s.getStatus() == SessionStatus.CONFIRMED) {
                    recAmt += gross;
                    recCount++;
                    totalGross += gross;
                    totalCommission += comm;
                } else if (s.getStatus() == SessionStatus.COMPLETED) {
                    recAmt += gross;
                    recCount++;
                    totalGross += gross;
                    totalCommission += comm;
                    if (gross > 0.0) {
                        String receivingStatus = p != null ? p.getPaymentReceivingStatus() : null;
                        if ("DISBURSED".equalsIgnoreCase(receivingStatus) || "PAYMENT_RECEIVED".equalsIgnoreCase(receivingStatus) || "Completed".equalsIgnoreCase(receivingStatus)) {
                            compAmt += net;
                            compCount++;
                        } else {
                            procAmt += net;
                            procCount++;
                        }
                    }
                } else if (s.getStatus() == SessionStatus.REQUESTED || s.getStatus() == SessionStatus.ACCEPTED) {
                    pendAmt += gross;
                    pendCount++;
                }
            }
        }

        AdminPaymentOverviewDTO overview = AdminPaymentOverviewDTO.builder()
                .paymentReceived(PaymentMetricDTO.builder()
                        .amount(Math.round(recAmt * 100.0) / 100.0)
                        .count(recCount)
                        .description("Total learner payments successfully received and held in platform account")
                        .build())
                .paymentProcessed(PaymentMetricDTO.builder()
                        .amount(Math.round(procAmt * 100.0) / 100.0)
                        .count(procCount)
                        .description("Payments currently processing for completed sessions (3-day escrow holding window)")
                        .build())
                .paymentCompleted(PaymentMetricDTO.builder()
                        .amount(Math.round(compAmt * 100.0) / 100.0)
                        .count(compCount)
                        .description("Disbursed mentor payouts successfully completed")
                        .build())
                .paymentPending(PaymentMetricDTO.builder()
                        .amount(Math.round(pendAmt * 100.0) / 100.0)
                        .count(pendCount)
                        .description("Bookings awaiting learner payment")
                        .build())
                .paymentReceivedAmount(Math.round(recAmt * 100.0) / 100.0)
                .paymentReceivedCount(recCount)
                .paymentProcessedAmount(Math.round(procAmt * 100.0) / 100.0)
                .paymentProcessedCount(procCount)
                .paymentCompletedAmount(Math.round(compAmt * 100.0) / 100.0)
                .paymentCompletedCount(compCount)
                .paymentPendingAmount(Math.round(pendAmt * 100.0) / 100.0)
                .paymentPendingCount(pendCount)
                .totalGrossVolume(Math.round(totalGross * 100.0) / 100.0)
                .totalPlatformCommissionEarned(Math.round(totalCommission * 100.0) / 100.0)
                .totalNetDisbursed(Math.round(compAmt * 100.0) / 100.0)
                .currency("INR")
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Admin payment overview retrieved successfully", overview));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<PayoutBatchResultDTO>> processEligiblePayouts() {
        long now = CommonUtils.getCurrentLongTime();
        List<PaymentDO> eligible = paymentDAO.findEligibleEscrowPayouts(now);

        List<Long> processedIds = new ArrayList<>();
        double totalDisbursed = 0.0;

        for (PaymentDO payment : eligible) {
            double netAmount = (payment.getNetPayoutAmount() != null && payment.getNetPayoutAmount() > 0.0)
                    ? payment.getNetPayoutAmount()
                    : payment.getPaymentAmount();

            payment.setPaymentReceivingStatus("DISBURSED");
            payment.setDisbursedAt(now);
            payment.setPayoutTransactionId("TXN_DISB_" + payment.getPaymentId() + "_" + now);
            paymentDAO.save(payment);

            processedIds.add(payment.getPaymentId());
            totalDisbursed += netAmount;

            if (notificationService != null && payment.getPaymentReceivedUserDO() != null) {
                try {
                    notificationService.createAndSendNotification(
                            null,
                            payment.getPaymentReceivedUserDO(),
                            "PAYOUT_DISBURSED",
                            payment.getPaymentId(),
                            "🎉 Payout of ₹" + String.format("%.2f", netAmount) + " has been released to your account after 3-day verification!"
                    );
                } catch (Exception e) {
                    log.warn("Failed to send payout notification to mentor: {}", e.getMessage());
                }
            }
        }

        totalDisbursed = Math.round(totalDisbursed * 100.0) / 100.0;
        log.info("Escrow batch execution: Processed {} payouts, total ₹{}", processedIds.size(), totalDisbursed);

        PayoutBatchResultDTO result = PayoutBatchResultDTO.builder()
                .totalProcessed(processedIds.size())
                .totalDisbursedAmount(totalDisbursed)
                .processedPaymentIds(processedIds)
                .executionTime(new java.util.Date(now).toString())
                .message("Successfully processed " + processedIds.size() + " eligible escrow payouts")
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Eligible escrow payouts processed successfully", result));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MentorPaymentItemDTO>> disburseSinglePayout(Long paymentId) {
        if (paymentId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "paymentId is required"));
        }

        PaymentDO payment = paymentDAO.findById(paymentId).orElse(null);
        if (payment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Payment record not found with ID: " + paymentId));
        }

        if ("RAISED".equalsIgnoreCase(payment.getDisputeStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Cannot disburse payment with an active unresolved dispute: " + payment.getDisputeReason()));
        }

        long now = CommonUtils.getCurrentLongTime();
        double netAmount = (payment.getNetPayoutAmount() != null && payment.getNetPayoutAmount() > 0.0)
                ? payment.getNetPayoutAmount()
                : payment.getPaymentAmount();

        payment.setPaymentReceivingStatus("DISBURSED");
        payment.setDisbursedAt(now);
        payment.setPayoutTransactionId("TXN_DISB_" + payment.getPaymentId() + "_" + now);
        PaymentDO saved = paymentDAO.save(payment);

        if (notificationService != null && saved.getPaymentReceivedUserDO() != null) {
            try {
                notificationService.createAndSendNotification(
                        null,
                        saved.getPaymentReceivedUserDO(),
                        "PAYOUT_DISBURSED",
                        saved.getPaymentId(),
                        "🎉 Payout of ₹" + String.format("%.2f", netAmount) + " has been manually released by admin!"
                );
            } catch (Exception e) {
                log.warn("Failed to send payout notification: {}", e.getMessage());
            }
        }

        MentorPaymentItemDTO dto = MentorPaymentItemDTO.builder()
                .paymentId(saved.getPaymentId())
                .amount(saved.getPaymentAmount())
                .grossAmount(saved.getPaymentAmount())
                .commissionPercentage(saved.getPlatformCommissionPercentage())
                .commissionDeductionAmount(saved.getPlatformCommissionAmount())
                .netPayoutAmount(saved.getNetPayoutAmount())
                .paymentStatus(saved.getPaymentStatus())
                .payoutStatus("PAYMENT_RECEIVED")
                .payoutStatusMessage("Payment of ₹" + String.format("%.2f", netAmount) + " released to mentor.")
                .disbursedAt(saved.getDisbursedAt())
                .payoutTransactionId(saved.getPayoutTransactionId())
                .disputeStatus(saved.getDisputeStatus())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Payout released successfully to mentor", dto));
    }

    @Override
    public ResponseEntity<ApiResponse<List<DisputedPaymentItemDTO>>> getDisputedPayments(int pageNo, int noOfRecords) {
        int pageIndex = Math.max(0, pageNo - 1);
        int pageSize = Math.max(1, Math.min(noOfRecords, 100));
        Pageable pageable = PageRequest.of(pageIndex, pageSize);

        Page<PaymentDO> page = paymentDAO.findDisputedPayments(pageable);
        List<DisputedPaymentItemDTO> items = new ArrayList<>();

        for (PaymentDO p : page.getContent()) {
            String topic = "Mentorship Session";
            if (p.getReferenceId() != null && liveSessionDAO != null) {
                Long sId = HashIdUtil.decodeOrParse(p.getReferenceId());
                if (sId != null) {
                    LiveSessionDO s = liveSessionDAO.findById(sId).orElse(null);
                    if (s != null && s.getTopic() != null) {
                        topic = s.getTopic();
                    }
                }
            }

            items.add(DisputedPaymentItemDTO.builder()
                    .paymentId(p.getPaymentId())
                    .sessionId(p.getReferenceId())
                    .topic(topic)
                    .learnerEmail(p.getPaymentByUserDO() != null ? p.getPaymentByUserDO().getEmailAddress() : null)
                    .learnerName(p.getPaymentByUserDO() != null ? p.getPaymentByUserDO().getFullName() : null)
                    .mentorEmail(p.getPaymentReceivedUserDO() != null ? p.getPaymentReceivedUserDO().getEmailAddress() : null)
                    .mentorName(p.getPaymentReceivedUserDO() != null ? p.getPaymentReceivedUserDO().getFullName() : null)
                    .paymentAmount(p.getPaymentAmount())
                    .platformCommissionAmount(p.getPlatformCommissionAmount())
                    .netPayoutAmount(p.getNetPayoutAmount())
                    .disputeStatus(p.getDisputeStatus())
                    .disputeReason(p.getDisputeReason())
                    .paymentReceivingStatus(p.getPaymentReceivingStatus())
                    .paymentTime(p.getPaymentTime())
                    .expectedPayoutDate(p.getExpectedPayoutDate())
                    .build());
        }

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(page.getNumber() + 1)
                .noOfRecords(page.getSize())
                .totalPages(page.getTotalPages())
                .totalRecords(page.getTotalElements())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Disputed payments retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<String>> resolveDispute(Long paymentId, DisputeResolutionRequestDTO request) {
        if (paymentId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "paymentId is required"));
        }

        PaymentDO payment = paymentDAO.findById(paymentId).orElse(null);
        if (payment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Payment record not found with ID: " + paymentId));
        }

        if (!"RAISED".equalsIgnoreCase(payment.getDisputeStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Payment does not have an active unresolved dispute (Current dispute status: " + payment.getDisputeStatus() + ")"));
        }

        long now = CommonUtils.getCurrentLongTime();
        String decision = request.getDecision();
        String adminNotes = (request.getAdminNotes() != null && !request.getAdminNotes().isBlank())
                ? " [Admin notes: " + request.getAdminNotes().trim() + "]"
                : "";

        if ("RELEASE_TO_MENTOR".equalsIgnoreCase(decision)) {
            payment.setDisputeStatus("RESOLVED");
            payment.setDisputeReason((payment.getDisputeReason() != null ? payment.getDisputeReason() : "") + " -> RESOLVED IN FAVOR OF MENTOR" + adminNotes);

            // If 3 days hold has already elapsed, disburse immediately; else resume hold
            if (payment.getExpectedPayoutDate() != null && payment.getExpectedPayoutDate() <= now) {
                payment.setPaymentReceivingStatus("DISBURSED");
                payment.setDisbursedAt(now);
                payment.setPayoutTransactionId("TXN_DISB_" + payment.getPaymentId() + "_" + now);
            } else {
                payment.setPaymentReceivingStatus("SESSION_COMPLETED_PAYMENT_PROCESSING");
            }
            paymentDAO.save(payment);

            if (notificationService != null && payment.getPaymentReceivedUserDO() != null) {
                try {
                    notificationService.createAndSendNotification(
                            null,
                            payment.getPaymentReceivedUserDO(),
                            "DISPUTE_RESOLVED_MENTOR",
                            payment.getPaymentId(),
                            "✅ Dispute review completed in your favor. Escrow payout has been unlocked/released."
                    );
                } catch (Exception e) {
                    log.warn("Failed to send dispute resolved notification to mentor: {}", e.getMessage());
                }
            }

            return ResponseEntity.ok(ApiResponse.success(200, "Dispute resolved in favor of mentor. Funds released/scheduled for disbursement.", "RELEASED_TO_MENTOR"));

        } else if ("REFUND_TO_LEARNER".equalsIgnoreCase(decision)) {
            payment.setDisputeStatus("RESOLVED_REFUNDED");
            payment.setPaymentStatus("REFUNDED");
            payment.setPaymentReceivingStatus("REFUNDED_TO_LEARNER");
            payment.setDisputeReason((payment.getDisputeReason() != null ? payment.getDisputeReason() : "") + " -> REFUNDED TO LEARNER" + adminNotes);
            paymentDAO.save(payment);

            if (notificationService != null && payment.getPaymentByUserDO() != null) {
                try {
                    notificationService.createAndSendNotification(
                            null,
                            payment.getPaymentByUserDO(),
                            "DISPUTE_REFUND_APPROVED",
                            payment.getPaymentId(),
                            "✅ Your dispute has been approved. A refund of ₹" + payment.getPaymentAmount() + " has been initiated."
                    );
                } catch (Exception e) {
                    log.warn("Failed to send dispute refund notification to learner: {}", e.getMessage());
                }
            }

            return ResponseEntity.ok(ApiResponse.success(200, "Dispute resolved in favor of learner. Payment marked as REFUNDED.", "REFUNDED_TO_LEARNER"));

        } else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid decision: " + decision + ". Supported: RELEASE_TO_MENTOR, REFUND_TO_LEARNER"));
        }
    }
}
