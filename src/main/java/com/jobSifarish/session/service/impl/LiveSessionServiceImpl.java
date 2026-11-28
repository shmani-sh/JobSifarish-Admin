package com.jobSifarish.session.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.dto.ChatRoomUtils;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.notification.service.NotificationService;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.payment.dto.SessionDisputeRequestDTO;
import com.jobSifarish.payment.dto.SessionDisputeResponseDTO;
import com.jobSifarish.session.dto.*;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.session.service.GoogleCalendarService;
import com.jobSifarish.session.service.LiveSessionService;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.dto.ProfileSessionDTO;
import com.jobSifarish.user.dto.SessionPricingRequest;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserRatingDO;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.HashIdUtil;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiveSessionServiceImpl implements LiveSessionService {

    private final UserDAO userDAO;
    private final MessageDAO messageDAO;
    private final PaymentDAO paymentDAO;
    private final UserRatingDAO userRatingDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final UserAuthContext userAuthContext;
    private final GoogleCalendarService googleCalendarService;
    private final NotificationService notificationService;

    @Value("${razorpay.webhook.secret:mock_secret}")
    private String razorpayWebhookSecret;

    @Autowired(required = false)
    private RazorpayClient razorpayClient;

    @Value("${razorpay.keyId:}")
    private String razorpayKeyId;

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> bookSession(BookSessionRequest request) {
        UserDO provider = userAuthContext.getAuthenticatedUser();

        // Enforce Mentor Rule 1: User MUST be an admin-verified mentor (mentorVerified = true)
        if (!provider.isMentorVerified()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only verified mentors can schedule sessions. Please submit your profile for mentor verification."));
        }

        // Enforce Mentor Rule 2: Mentor must currently be available for sessions (availableForSession = true)
        if (!provider.isAvailableForSession()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You are currently marked as unavailable for sessions. Please toggle your availability ON in your profile."));
        }

        String targetLearnerIdStr = request.resolveTargetLearnerUserId();
        Long learnerId = HashIdUtil.decodeOrParse(targetLearnerIdStr);
        if (learnerId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid learner/taker user ID"));
        }

        if (provider.getUserId().equals(learnerId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot book or schedule a session with yourself"));
        }

        UserDO learner = userDAO.findById(learnerId).orElse(null);
        if (learner == null || learner.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Learner user not found or unavailable"));
        }

        // Determine effective rate and discount
        double rate = (request.getNegotiatedRatePerMinute() != null)
                ? request.getNegotiatedRatePerMinute()
                : (provider.getSessionRatePerMinute() != null ? provider.getSessionRatePerMinute() : 0.0);

        double discount = (request.getNegotiatedDiscountPercentage() != null)
                ? request.getNegotiatedDiscountPercentage()
                : (provider.getSessionDiscountPercentage() != null ? provider.getSessionDiscountPercentage() : 0.0);

        int duration = request.getDurationMinutes();
        double basePrice = duration * rate;
        double totalPrice = basePrice * (1.0 - (discount / 100.0));
        totalPrice = Math.max(0.0, Math.round(totalPrice * 100.0) / 100.0);

        long startTime = request.getScheduledStartTime();
        long endTime = startTime + (duration * 60L * 1000L);
        long now = CommonUtils.getCurrentLongTime();

        LiveSessionDO session = LiveSessionDO.builder()
                .provider(provider)
                .learner(learner)
                .createdBy(provider)
                .topic(request.getTopic().trim())
                .agenda(request.getAgenda() != null ? request.getAgenda().trim() : null)
                .scheduledStartTime(startTime)
                .scheduledEndTime(endTime)
                .durationMinutes(duration)
                .ratePerMinute(rate)
                .discountPercentage(discount)
                .totalAmount(totalPrice)
                .currency("INR")
                .status(SessionStatus.REQUESTED)
                .meetingUrl(null)
                .createdAt(now)
                .updatedAt(now)
                .build();

        LiveSessionDO saved = liveSessionDAO.save(session);
        log.info("Live session scheduled by provider: id={}, provider={}, learner={}, amount={}",
                saved.getSessionId(), provider.getEmailAddress(), learner.getEmailAddress(), saved.getTotalAmount());

        // Automatically inject interactive Session Card into chat thread
        postSessionCardToChat(provider, learner, saved, "CREATED",
                "📅 Mentorship Session Proposal created: " + saved.getTopic() + " (₹" + saved.getTotalAmount() + ")");

        try {
            notificationService.createAndSendNotification(
                    provider,
                    learner,
                    "SESSION_REQUESTED",
                    saved.getSessionId(),
                    "📅 New Mentorship Session proposed by " + provider.getFullName() + ": " + saved.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Live session scheduled successfully",
                        SessionItemDTO.fromEntity(saved, provider.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> updateSession(String sessionIdStr, UpdateSessionRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Session not found"));
        }

        boolean isProvider = currentUser.getUserId().equals(session.getProvider().getUserId());
        boolean isLearner = currentUser.getUserId().equals(session.getLearner().getUserId());
        if (!isProvider && !isLearner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to edit this session"));
        }

        if (session.getStatus() != SessionStatus.REQUESTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Session terms can only be edited while in REQUESTED status. Current status: " + session.getStatus()));
        }

        if (request.getTopic() != null && !request.getTopic().isBlank()) {
            session.setTopic(request.getTopic().trim());
        }
        if (request.getAgenda() != null) {
            session.setAgenda(request.getAgenda().trim());
        }
        if (request.getRatePerMinute() != null) {
            session.setRatePerMinute(request.getRatePerMinute());
        }
        if (request.getDiscountPercentage() != null) {
            session.setDiscountPercentage(request.getDiscountPercentage());
        }
        if (request.getDurationMinutes() != null) {
            session.setDurationMinutes(request.getDurationMinutes());
        }
        if (request.getScheduledStartTime() != null) {
            session.setScheduledStartTime(request.getScheduledStartTime());
        }

        // Recalculate end time and total price
        long endTime = session.getScheduledStartTime() + (session.getDurationMinutes() * 60L * 1000L);
        session.setScheduledEndTime(endTime);

        double basePrice = session.getDurationMinutes() * session.getRatePerMinute();
        double discount = session.getDiscountPercentage() != null ? session.getDiscountPercentage() : 0.0;
        double totalPrice = basePrice * (1.0 - (discount / 100.0));
        session.setTotalAmount(Math.max(0.0, Math.round(totalPrice * 100.0) / 100.0));
        session.setUpdatedAt(CommonUtils.getCurrentLongTime());

        LiveSessionDO updated = liveSessionDAO.save(session);
        log.info("Live session updated: id={}, newAmount={}", updated.getSessionId(), updated.getTotalAmount());

        UserDO otherUser = isProvider ? session.getLearner() : session.getProvider();
        postSessionCardToChat(currentUser, otherUser, updated, "UPDATED",
                "✏️ Live Session terms updated: ₹" + updated.getRatePerMinute() + "/min (Total: ₹" + updated.getTotalAmount() + ")");

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    otherUser,
                    "SESSION_UPDATED",
                    updated.getSessionId(),
                    "✏️ Session terms updated for: " + updated.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Session updated successfully",
                SessionItemDTO.fromEntity(updated, currentUser.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> updateSessionStatus(String sessionIdStr, SessionStatusUpdateRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Session not found"));
        }

        boolean isProvider = currentUser.getUserId().equals(session.getProvider().getUserId());
        boolean isLearner = currentUser.getUserId().equals(session.getLearner().getUserId());
        if (!isProvider && !isLearner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized for this session"));
        }

        SessionStatus targetStatus = request.getStatus();
        if (targetStatus == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Valid status is required: ACCEPTED, REJECTED, CANCELLED, COMPLETED"));
        }
        long now = CommonUtils.getCurrentLongTime();

        switch (targetStatus) {
            case ACCEPTED -> {
                boolean isCreator = session.getCreatedBy() != null && session.getCreatedBy().getUserId().equals(currentUser.getUserId());
                if (isCreator) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "You cannot accept a session offer that you created"));
                }
                if (session.getStatus() != SessionStatus.REQUESTED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Session is not in REQUESTED status"));
                }
                session.setStatus(SessionStatus.ACCEPTED);
                if (request.getGoogleMeetUrl() != null && !request.getGoogleMeetUrl().isBlank()) {
                    session.setMeetingUrl(request.getGoogleMeetUrl().trim());
                }

                // If session is ₹0 (Free consultation), auto-confirm immediately and generate Meet link
                if (session.getTotalAmount() != null && session.getTotalAmount() <= 0.0) {
                    session.setStatus(SessionStatus.CONFIRMED);
                    if (session.getMeetingUrl() == null || session.getMeetingUrl().isBlank()) {
                        session.setMeetingUrl(googleCalendarService.createMeetingEvent(session));
                    } else {
                        googleCalendarService.createMeetingEvent(session);
                    }
                }

                session.setUpdatedAt(now);
                liveSessionDAO.save(session);


                UserDO recipient = isProvider ? session.getLearner() : session.getProvider();
                postSessionCardToChat(currentUser, recipient, session, "ACCEPTED",
                        "✅ Session accepted by " + currentUser.getFullName() + "! Total: ₹" + session.getTotalAmount());

                try {
                    notificationService.createAndSendNotification(
                            currentUser,
                            recipient,
                            "SESSION_ACCEPTED",
                            session.getSessionId(),
                            "✅ Session accepted by " + currentUser.getFullName() + " for: " + session.getTopic()
                    );
                } catch (Exception e) {
                    log.warn("Failed to send session notification: {}", e.getMessage());
                }
            }
            case REJECTED -> {
                boolean isCreator = session.getCreatedBy() != null && session.getCreatedBy().getUserId().equals(currentUser.getUserId());
                if (isCreator) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "You cannot reject a session that you created; use CANCEL instead"));
                }
                if (session.getStatus() != SessionStatus.REQUESTED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Session is not in REQUESTED status"));
                }
                session.setStatus(SessionStatus.REJECTED);
                session.setCancellationReason(request.getReason());
                session.setUpdatedAt(now);
                liveSessionDAO.save(session);

                UserDO recipient = isProvider ? session.getLearner() : session.getProvider();
                postSessionCardToChat(currentUser, recipient, session, "REJECTED",
                        "❌ Session offer declined by " + currentUser.getFullName() +
                                (request.getReason() != null ? " Reason: " + request.getReason() : ""));

                try {
                    notificationService.createAndSendNotification(
                            currentUser,
                            recipient,
                            "SESSION_REJECTED",
                            session.getSessionId(),
                            "❌ Session offer declined by " + currentUser.getFullName() + " for: " + session.getTopic()
                    );
                } catch (Exception e) {
                    log.warn("Failed to send session notification: {}", e.getMessage());
                }
            }
            case CANCELLED -> {
                if (session.getStatus() != SessionStatus.REQUESTED && session.getStatus() != SessionStatus.ACCEPTED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Cannot cancel a session in " + session.getStatus() + " status"));
                }
                session.setStatus(SessionStatus.CANCELLED);
                session.setCancellationReason(request.getReason());
                session.setUpdatedAt(now);
                liveSessionDAO.save(session);

                UserDO otherUser = isProvider ? session.getLearner() : session.getProvider();
                postSessionCardToChat(currentUser, otherUser, session, "CANCELLED",
                        "🚫 Session was cancelled by " + currentUser.getFullName());

                try {
                    notificationService.createAndSendNotification(
                            currentUser,
                            otherUser,
                            "SESSION_CANCELLED",
                            session.getSessionId(),
                            "🚫 Session was cancelled by " + currentUser.getFullName() + " for: " + session.getTopic()
                    );
                } catch (Exception e) {
                    log.warn("Failed to send session notification: {}", e.getMessage());
                }
            }
            case COMPLETED -> {
                if (!isProvider) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(ApiResponse.error(403, "Only the provider can mark session complete"));
                }
                if (session.getStatus() != SessionStatus.CONFIRMED) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ApiResponse.error(400, "Only CONFIRMED sessions can be marked complete"));
                }
                session.setStatus(SessionStatus.COMPLETED);
                session.setUpdatedAt(now);
                liveSessionDAO.save(session);

                // Update Escrow payment to SESSION_COMPLETED_PAYMENT_PROCESSING with 3-day hold window
                PaymentDO payment = session.getPayment();
                if (payment == null && session.getRazorpayOrderId() != null) {
                    payment = paymentDAO.findByOrderId(session.getRazorpayOrderId()).orElse(null);
                }
                if (payment == null) {
                    payment = paymentDAO.findByReferenceId(session.getSessionId().toString()).orElse(null);
                }
                if (payment != null) {
                    long threeDaysMs = 3L * 24 * 60 * 60 * 1000L;
                    payment.setPaymentReceivingStatus("SESSION_COMPLETED_PAYMENT_PROCESSING");
                    payment.setExpectedPayoutDate(now + threeDaysMs);
                    paymentDAO.save(payment);
                    log.info("Session {} completed: Payment {} moved to 3-day escrow processing until {}",
                            session.getSessionId(), payment.getPaymentId(), now + threeDaysMs);
                }

                postSessionCardToChat(currentUser, session.getLearner(), session, "COMPLETED",
                        "🎉 Live session successfully completed!");

                try {
                    notificationService.createAndSendNotification(
                            currentUser,
                            session.getLearner(),
                            "SESSION_COMPLETED",
                            session.getSessionId(),
                            "🎉 Live session completed: " + session.getTopic() + ". Please leave a review!"
                    );
                } catch (Exception e) {
                    log.warn("Failed to send session notification: {}", e.getMessage());
                }
            }
            default -> {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "Invalid status transition: " + targetStatus + ". Supported: ACCEPTED, REJECTED, CANCELLED, COMPLETED"));
            }
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Session status updated to " + session.getStatus(),
                SessionItemDTO.fromEntity(session, currentUser.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionPaymentOrderDTO>> createPaymentOrder(String sessionIdStr) {
        UserDO learner = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Session not found"));
        }

        if (!learner.getUserId().equals(session.getLearner().getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only the session learner can pay for this session"));
        }

        if (session.getStatus() != SessionStatus.ACCEPTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Session must be ACCEPTED before initiating payment. Current status: " + session.getStatus()));
        }

        // Return existing order ID if already created
        if (session.getRazorpayOrderId() != null && !session.getRazorpayOrderId().isBlank()) {
            return ResponseEntity.ok(ApiResponse.success(200, "Order retrieved successfully",
                    SessionPaymentOrderDTO.builder()
                            .sessionId(HashIdUtil.encode(session.getSessionId()))
                            .razorpayOrderId(session.getRazorpayOrderId())
                            .amount(session.getTotalAmount())
                            .currency(session.getCurrency())
                            .razorpayKeyId(razorpayKeyId)
                            .build()));
        }

        String orderId;
        long amountInPaise = Math.round(session.getTotalAmount() * 100.0);

        if (razorpayClient != null) {
            try {
                JSONObject orderReq = new JSONObject();
                orderReq.put("amount", amountInPaise);
                orderReq.put("currency", session.getCurrency());
                orderReq.put("receipt", "session_rcpt_" + session.getSessionId());
                orderReq.put("payment_capture", 1);
                Order createdOrder = razorpayClient.orders.create(orderReq);
                orderId = createdOrder.get("id");
            } catch (Exception e) {
                log.error("Razorpay order creation failed: {}", e.getMessage());
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ApiResponse.error(500, "Failed to initialize payment gateway order: " + e.getMessage()));
            }
        } else {
            // Mock gateway fallback for testing/dev environments
            orderId = "order_mock_" + UUID.randomUUID().toString().substring(0, 14);
            log.info("Mock Razorpay order generated: {}", orderId);
        }

        session.setRazorpayOrderId(orderId);
        session.setUpdatedAt(CommonUtils.getCurrentLongTime());
        liveSessionDAO.save(session);

        return ResponseEntity.ok(ApiResponse.success(200, "Payment order created successfully",
                SessionPaymentOrderDTO.builder()
                        .sessionId(HashIdUtil.encode(session.getSessionId()))
                        .razorpayOrderId(orderId)
                        .amount(session.getTotalAmount())
                        .currency(session.getCurrency())
                        .razorpayKeyId(razorpayKeyId)
                        .build()));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> verifyPayment(String sessionIdStr, VerifySessionPaymentRequest request) {
        UserDO learner = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Session not found"));
        }

        if (!learner.getUserId().equals(session.getLearner().getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only the session learner can verify payment"));
        }

        if (session.getStatus() != SessionStatus.ACCEPTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Session is not awaiting payment. Status: " + session.getStatus()));
        }

        long now = CommonUtils.getCurrentLongTime();

        // 1. Mark session as CONFIRMED
        session.setStatus(SessionStatus.CONFIRMED);
        session.setRazorpayPaymentId(request.getRazorpayPaymentId());
        session.setRazorpayOrderId(request.getRazorpayOrderId());

        // 2. Automatically generate Google Meet URL and dispatch calendar invite
        if (session.getMeetingUrl() == null || session.getMeetingUrl().isBlank()) {
            session.setMeetingUrl(googleCalendarService.createMeetingEvent(session));
        } else {
            googleCalendarService.createMeetingEvent(session);
        }

        // 3. Record Payment transaction
        PaymentDO payment = new PaymentDO();
        payment.setPaymentByUserDO(learner);
        payment.setPaymentReceivedUserDO(session.getProvider());
        payment.setPaymentAmount(session.getTotalAmount());
        payment.setPaymentTime(now);
        payment.setOrderId(request.getRazorpayOrderId());
        payment.setTransactionId(request.getRazorpayPaymentId());
        payment.setPaymentStatus("SUCCESS");
        payment.setPaymentReceivingStatus("Completed");
        PaymentDO savedPayment = paymentDAO.save(payment);
        session.setPayment(savedPayment);
        session.setUpdatedAt(now);

        LiveSessionDO confirmedSession = liveSessionDAO.save(session);
        log.info("Session payment confirmed: id={}, meetUrl={}", confirmedSession.getSessionId(), confirmedSession.getMeetingUrl());

        // 4. Post interactive confirmation to chat thread
        postSessionCardToChat(learner, session.getProvider(), confirmedSession, "CONFIRMED",
                "🎉 Payment complete! Live Session Confirmed. Google Meet Link: " + confirmedSession.getMeetingUrl());

        try {
            notificationService.createAndSendNotification(
                    learner,
                    session.getProvider(),
                    "SESSION_CONFIRMED",
                    confirmedSession.getSessionId(),
                    "🎉 Payment confirmed for session: " + confirmedSession.getTopic() + "! Meeting Link: " + confirmedSession.getMeetingUrl()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Payment verified successfully",
                SessionItemDTO.fromEntity(confirmedSession, learner.getUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SessionItemDTO>>> getBookedSessions(int pageNo, int noOfRecords, SessionStatus status) {
        UserDO learner = userAuthContext.getAuthenticatedUser();
        Pageable pageable = PageRequest.of(Math.max(0, pageNo - 1), Math.min(noOfRecords, 100));

        Page<LiveSessionDO> page = liveSessionDAO.findByLearnerAndStatus(learner, status, pageable);

        List<SessionItemDTO> items = page.getContent().stream()
                .map(s -> SessionItemDTO.fromEntity(s, learner.getUserId()))
                .toList();

        PageMetadata meta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalPages(page.getTotalPages())
                .totalRecords(page.getTotalElements())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Booked sessions retrieved successfully", items, meta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SessionItemDTO>>> getHostedSessions(int pageNo, int noOfRecords, SessionStatus status) {
        UserDO provider = userAuthContext.getAuthenticatedUser();
        Pageable pageable = PageRequest.of(Math.max(0, pageNo - 1), Math.min(noOfRecords, 100));

        Page<LiveSessionDO> page = liveSessionDAO.findByProviderAndStatus(provider, status, pageable);

        List<SessionItemDTO> items = page.getContent().stream()
                .map(s -> SessionItemDTO.fromEntity(s, provider.getUserId()))
                .toList();

        PageMetadata meta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalPages(page.getTotalPages())
                .totalRecords(page.getTotalElements())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Hosted sessions retrieved successfully", items, meta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<SessionItemDTO>> getSessionDetails(String sessionIdStr) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Session retrieved successfully",
                SessionItemDTO.fromEntity(session, currentUser != null ? currentUser.getUserId() : null)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> updateMeetingUrl(String sessionIdStr, String meetingUrl) {
        UserDO provider = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        if (!provider.getUserId().equals(session.getProvider().getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only the provider can update meeting URL"));
        }

        session.setMeetingUrl(meetingUrl != null ? meetingUrl.trim() : null);
        session.setUpdatedAt(CommonUtils.getCurrentLongTime());
        LiveSessionDO updated = liveSessionDAO.save(session);

        try {
            googleCalendarService.createMeetingEvent(updated);
        } catch (Exception ignored) {
        }

        postSessionCardToChat(provider, session.getLearner(), updated, "MEETING_URL_UPDATED",
                "🔗 Google Meet link updated: " + updated.getMeetingUrl());

        try {
            notificationService.createAndSendNotification(
                    provider,
                    session.getLearner(),
                    "SESSION_MEETING_URL_UPDATED",
                    updated.getSessionId(),
                    "🔗 Meeting link updated for session: " + updated.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Meeting URL updated successfully",
                SessionItemDTO.fromEntity(updated, provider.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> requestReschedule(String sessionIdStr, RescheduleSessionRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        boolean isProvider = currentUser.getUserId().equals(session.getProvider().getUserId());
        boolean isLearner = currentUser.getUserId().equals(session.getLearner().getUserId());
        if (!isProvider && !isLearner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You are not authorized for this session"));
        }

        if (session.getStatus() != SessionStatus.ACCEPTED && session.getStatus() != SessionStatus.CONFIRMED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Reschedule can only be requested for ACCEPTED or CONFIRMED sessions. Current status: " + session.getStatus()));
        }

        long now = CommonUtils.getCurrentLongTime();
        if (request.getNewScheduledStartTime() == null || request.getNewScheduledStartTime() <= now) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Proposed start time must be a future timestamp"));
        }

        session.setPreRescheduleStatus(session.getStatus());
        session.setStatus(SessionStatus.RESCHEDULE_REQUESTED);
        session.setRescheduledStartTime(request.getNewScheduledStartTime());
        session.setRescheduleReason(request.getReason());
        session.setRescheduleRequestedBy(currentUser);
        session.setUpdatedAt(now);

        LiveSessionDO saved = liveSessionDAO.save(session);

        UserDO recipient = isProvider ? session.getLearner() : session.getProvider();
        postSessionCardToChat(currentUser, recipient, saved, "RESCHEDULE_REQUESTED",
                "⏳ Reschedule proposed by " + currentUser.getFullName() +
                        (request.getReason() != null ? " (Reason: " + request.getReason() + ")" : ""));

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    recipient,
                    "SESSION_RESCHEDULE_REQUESTED",
                    saved.getSessionId(),
                    "⏳ Reschedule proposed by " + currentUser.getFullName() + " for session: " + saved.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Reschedule request submitted successfully",
                SessionItemDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> acceptReschedule(String sessionIdStr) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        boolean isProvider = currentUser.getUserId().equals(session.getProvider().getUserId());
        boolean isLearner = currentUser.getUserId().equals(session.getLearner().getUserId());
        if (!isProvider && !isLearner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You are not authorized for this session"));
        }

        if (session.getStatus() != SessionStatus.RESCHEDULE_REQUESTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Session does not have a pending reschedule request. Current status: " + session.getStatus()));
        }

        if (session.getRescheduleRequestedBy() != null && session.getRescheduleRequestedBy().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot accept your own reschedule request"));
        }

        long now = CommonUtils.getCurrentLongTime();
        session.setScheduledStartTime(session.getRescheduledStartTime());
        session.setScheduledEndTime(session.getRescheduledStartTime() + (session.getDurationMinutes() * 60L * 1000L));

        SessionStatus restored = session.getPreRescheduleStatus() != null ? session.getPreRescheduleStatus() : SessionStatus.CONFIRMED;
        session.setStatus(restored);

        session.setRescheduledStartTime(null);
        session.setRescheduleReason(null);
        session.setRescheduleRequestedBy(null);
        session.setPreRescheduleStatus(null);
        session.setUpdatedAt(now);

        // Update calendar invite if already confirmed
        if (restored == SessionStatus.CONFIRMED && session.getMeetingUrl() != null) {
            try {
                googleCalendarService.createMeetingEvent(session);
            } catch (Exception ignored) {
            }
        }

        LiveSessionDO saved = liveSessionDAO.save(session);

        UserDO recipient = isProvider ? session.getLearner() : session.getProvider();
        postSessionCardToChat(currentUser, recipient, saved, "RESCHEDULED",
                "✅ Reschedule accepted by " + currentUser.getFullName() + "! New start time updated.");

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    recipient,
                    "SESSION_RESCHEDULE_ACCEPTED",
                    saved.getSessionId(),
                    "✅ Reschedule accepted by " + currentUser.getFullName() + " for session: " + saved.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Reschedule accepted successfully",
                SessionItemDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> rejectReschedule(String sessionIdStr, String reason) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        boolean isProvider = currentUser.getUserId().equals(session.getProvider().getUserId());
        boolean isLearner = currentUser.getUserId().equals(session.getLearner().getUserId());
        if (!isProvider && !isLearner) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, "You are not authorized for this session"));
        }

        if (session.getStatus() != SessionStatus.RESCHEDULE_REQUESTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Session does not have a pending reschedule request. Current status: " + session.getStatus()));
        }

        if (session.getRescheduleRequestedBy() != null && session.getRescheduleRequestedBy().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot reject your own reschedule request; please wait for the peer's response"));
        }

        long now = CommonUtils.getCurrentLongTime();
        SessionStatus restored = session.getPreRescheduleStatus() != null ? session.getPreRescheduleStatus() : SessionStatus.CONFIRMED;
        session.setStatus(restored);

        session.setRescheduledStartTime(null);
        session.setRescheduleReason(null);
        session.setRescheduleRequestedBy(null);
        session.setPreRescheduleStatus(null);
        session.setUpdatedAt(now);

        LiveSessionDO saved = liveSessionDAO.save(session);

        UserDO recipient = isProvider ? session.getLearner() : session.getProvider();
        postSessionCardToChat(currentUser, recipient, saved, "RESCHEDULE_DECLINED",
                "❌ Reschedule proposal declined by " + currentUser.getFullName() +
                        (reason != null && !reason.isBlank() ? " (" + reason + ")" : "") + ". Original schedule maintained.");

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    recipient,
                    "SESSION_RESCHEDULE_DECLINED",
                    saved.getSessionId(),
                    "❌ Reschedule declined by " + currentUser.getFullName() + " for session: " + saved.getTopic()
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        return ResponseEntity.ok(ApiResponse.success(200, "Reschedule proposal declined",
                SessionItemDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> downloadCalendarInvite(String sessionIdStr) {
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.notFound().build();
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }

        String ics = googleCalendarService.generateIcsContent(session);
        byte[] bytes = ics.getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"invite-" + sessionId + ".ics\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .body(bytes);
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProfileSessionDTO>> toggleAvailability() {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "User is not authenticated"));
        }

        UserDO user = userDAO.findById(currentUser.getUserId()).orElse(currentUser);

        if (user.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Your account is blocked"));
        }

        boolean targetStatus = !user.isAvailableForSession();

        if (targetStatus && !user.isMentorVerified()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only verified mentors can be open for live sessions. Please complete mentor verification first."));
        }

        user.setAvailableForSession(targetStatus);
        UserDO saved = userDAO.save(user);
        log.info("User {} session availability toggled to {}", user.getEmailAddress(), saved.isAvailableForSession());
        return ResponseEntity.ok(ApiResponse.success(200, "Session availability updated successfully",
                ProfileSessionDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProfileSessionDTO>> updateRate(SessionPricingRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (request.getSessionRatePerMinute() != null) {
            currentUser.setSessionRatePerMinute(request.getSessionRatePerMinute());
        }
        if (request.getSessionDiscountPercentage() != null) {
            currentUser.setSessionDiscountPercentage(request.getSessionDiscountPercentage());
        }
        UserDO saved = userDAO.save(currentUser);
        log.info("User {} updated session rate={}, discount={}%",
                currentUser.getEmailAddress(), saved.getSessionRatePerMinute(), saved.getSessionDiscountPercentage());
        return ResponseEntity.ok(ApiResponse.success(200, "Session rate updated successfully",
                ProfileSessionDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionItemDTO>> reviewSession(String sessionIdStr, SessionReviewRequest request) {
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
        }

        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (!session.getLearner().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only the learner who attended this session can submit a review"));
        }

        if (session.getStatus() != SessionStatus.COMPLETED) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(400, "Only completed sessions can be reviewed. Current status is " + session.getStatus()));
        }

        if (session.getRatingValue() != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "This session has already been reviewed"));
        }

        long now = CommonUtils.getCurrentLongTime();
        session.setRatingValue(request.getRatingValue());
        session.setReviewComment(request.getReview() != null ? request.getReview().trim() : null);
        session.setReviewedAt(now);
        session.setUpdatedAt(now);
        LiveSessionDO saved = liveSessionDAO.save(session);

        UserDO mentor = session.getProvider();
        UserRatingDO existingRating = null;
        try {
            existingRating = userRatingDAO.findByRemarkForUser(currentUser, mentor);
        } catch (Exception ignored) {
        }
        UserRatingDO ratingDO;
        if (existingRating != null) {
            ratingDO = existingRating;
            ratingDO.setRatingValue(request.getRatingValue());
            ratingDO.setUserRemark(request.getReview() != null ? request.getReview().trim() : "Review for session: " + session.getTopic());
            ratingDO.setCreatedTime(now);
            ratingDO.setLiveSessionId(session.getSessionId());
            ratingDO.setVerifiedSession(true);
        } else {
            ratingDO = UserRatingDO.builder()
                    .ratedByUserDO(currentUser)
                    .ratedForUserDO(mentor)
                    .ratingValue(request.getRatingValue())
                    .userRemark(request.getReview() != null ? request.getReview().trim() : "Review for session: " + session.getTopic())
                    .createdTime(now)
                    .liveSessionId(session.getSessionId())
                    .verifiedSession(true)
                    .build();
        }
        userRatingDAO.save(ratingDO);

        try {
            double overall = userRatingDAO.getOverAllRatingValue(mentor.getUserId());
            mentor.setOverAllRating(Math.round(overall * 100.0) / 100.0);
            userDAO.save(mentor);
        } catch (Exception e) {
            log.warn("Could not recalculate mentor overall rating: {}", e.getMessage());
        }

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    mentor,
                    "SESSION_REVIEWED",
                    saved.getSessionId(),
                    "\u2B50 " + currentUser.getFullName() + " reviewed your session with " + request.getRatingValue() + " stars!"
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    mentor,
                    "SESSION_REVIEWED",
                    saved.getSessionId(),
                    "⭐ " + currentUser.getFullName() + " reviewed your session with " + request.getRatingValue() + " stars!"
            );
        } catch (Exception e) {
            log.warn("Failed to send session notification: {}", e.getMessage());
        }

        log.info("Session {} reviewed with {} stars by {}", saved.getSessionId(), request.getRatingValue(), currentUser.getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Session review submitted successfully",
                SessionItemDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> processRazorpayWebhook(String payload, String signature) {
        log.info("Received Razorpay webhook event");
        if (payload == null || payload.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Empty webhook payload"));
        }

        try {
            JSONObject json = new JSONObject(payload);
            String event = json.optString("event");
            log.info("Razorpay webhook event: {}", event);

            if ("payment.captured".equals(event) || "order.paid".equals(event)) {
                String orderId = null;
                String paymentId = null;

                JSONObject payloadObj = json.optJSONObject("payload");
                if (payloadObj != null) {
                    JSONObject paymentEntity = payloadObj.optJSONObject("payment") != null
                            ? payloadObj.getJSONObject("payment").optJSONObject("entity") : null;
                    if (paymentEntity != null) {
                        orderId = paymentEntity.optString("order_id");
                        paymentId = paymentEntity.optString("id");
                    }
                    if ((orderId == null || orderId.isBlank()) && payloadObj.optJSONObject("order") != null) {
                        JSONObject orderEntity = payloadObj.getJSONObject("order").optJSONObject("entity");
                        if (orderEntity != null) {
                            orderId = orderEntity.optString("id");
                        }
                    }
                }

                if (orderId != null && !orderId.isBlank()) {
                    Optional<LiveSessionDO> optSession = liveSessionDAO.findByRazorpayOrderId(orderId);
                    if (optSession.isPresent()) {
                        LiveSessionDO session = optSession.get();
                        if (session.getStatus() != SessionStatus.CONFIRMED && session.getStatus() != SessionStatus.COMPLETED) {
                            long now = CommonUtils.getCurrentLongTime();
                            session.setStatus(SessionStatus.CONFIRMED);
                            session.setRazorpayPaymentId(paymentId != null ? paymentId : session.getRazorpayPaymentId());
                            if (session.getMeetingUrl() == null || session.getMeetingUrl().isBlank()) {
                                session.setMeetingUrl(googleCalendarService.createMeetingEvent(session));
                            } else {
                                googleCalendarService.createMeetingEvent(session);
                            }

                            if (session.getPayment() == null) {
                                PaymentDO payment = new PaymentDO();
                                payment.setPaymentByUserDO(session.getLearner());
                                payment.setPaymentReceivedUserDO(session.getProvider());
                                payment.setPaymentAmount(session.getTotalAmount());
                                payment.setPaymentTime(now);
                                payment.setOrderId(orderId);
                                payment.setTransactionId(paymentId);
                                payment.setPaymentStatus("SUCCESS");
                                payment.setPaymentReceivingStatus("Completed");
                                session.setPayment(paymentDAO.save(payment));
                            }

                            session.setUpdatedAt(now);
                            LiveSessionDO confirmedSession = liveSessionDAO.save(session);
                            log.info("Session {} confirmed via webhook orderId {}", confirmedSession.getSessionId(), orderId);

                            postSessionCardToChat(confirmedSession.getLearner(), confirmedSession.getProvider(), confirmedSession,
                                    "CONFIRMED", "Payment confirmed via Webhook! Meeting URL unlocked: " + confirmedSession.getMeetingUrl());

                            try {
                                notificationService.createAndSendNotification(
                                        confirmedSession.getLearner(),
                                        confirmedSession.getProvider(),
                                        "SESSION_CONFIRMED",
                                        confirmedSession.getSessionId(),
                                        "🎉 Payment confirmed via Webhook for session: " + confirmedSession.getTopic() + "! Meeting URL: " + confirmedSession.getMeetingUrl()
                                );
                            } catch (Exception e) {
                                log.warn("Failed to send session notification: {}", e.getMessage());
                            }
                        }
                    }
                }
            }
            return ResponseEntity.ok(ApiResponse.success(200, "Webhook processed successfully", null));
        } catch (Exception e) {
            log.error("Failed to process Razorpay webhook: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error processing webhook"));
        }
    }

    private void postSessionCardToChat(UserDO sender, UserDO receiver, LiveSessionDO session, String eventType, String text) {
        try {
            String chatRoomId = ChatRoomUtils.getChatRoomId(sender.getUserId(), receiver.getUserId());
            long now = CommonUtils.getCurrentLongTime();

            MessageDO message = MessageDO.builder()
                    .chatRoomId(chatRoomId)
                    .senderUserDO(sender)
                    .recievedUserDO(receiver)
                    .ownerUserDO(sender)
                    .message(text)
                    .mType("SESSION_CARD")
                    .liveSession(session)
                    .meetingScheduleStartTime(session.getScheduledStartTime())
                    .meetingScheduleEndTime(session.getScheduledEndTime())
                    .meetingComment(session.getTopic())
                    .meetingRequestStatus(session.getStatus().name())
                    .liveSessionMeetingUrl(session.getMeetingUrl())
                    .sendTime(now)
                    .isMessageRead(false)
                    .isDeleted(false)
                    .build();
            messageDAO.save(message);
        } catch (Exception e) {
            log.warn("Failed to post session card to chat thread: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SessionUserDTO>>> getSessionCandidates(String search) {
        UserDO currentUser = null;
        try {
            currentUser = userAuthContext.getAuthenticatedUser();
        } catch (Exception ignored) {
        }
        final Long currentUserId = currentUser != null ? currentUser.getUserId() : null;
        List<UserDO> allUsers = userDAO.findAll();
        List<SessionUserDTO> candidates = allUsers.stream()
                .filter(u -> !u.isUserBlocked())
                .filter(u -> !u.getUserId().equals(currentUserId))
                .filter(u -> {
                    if (search == null || search.isBlank()) return true;
                    String q = search.toLowerCase();
                    return (u.getFullName() != null && u.getFullName().toLowerCase().contains(q))
                            || (u.getEmailAddress() != null && u.getEmailAddress().toLowerCase().contains(q));
                })
                .limit(50)
                .map(SessionUserDTO::fromEntity)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(200, "Candidates fetched", candidates));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<SessionDisputeResponseDTO>> raiseSessionDispute(
            String sessionIdStr, SessionDisputeRequestDTO request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long sessionId = HashIdUtil.decodeOrParse(sessionIdStr);
        if (sessionId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Invalid session ID"));
        }

        LiveSessionDO session = liveSessionDAO.findById(sessionId).orElse(null);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Session not found"));
        }

        if (!currentUser.getUserId().equals(session.getLearner().getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only the session learner is authorized to raise a dispute"));
        }

        if (session.getStatus() != SessionStatus.COMPLETED && session.getStatus() != SessionStatus.CONFIRMED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Disputes can only be raised for confirmed or completed sessions"));
        }

        PaymentDO payment = session.getPayment();
        if (payment == null && session.getRazorpayOrderId() != null) {
            payment = paymentDAO.findByOrderId(session.getRazorpayOrderId()).orElse(null);
        }
        if (payment == null) {
            payment = paymentDAO.findByReferenceId(session.getSessionId().toString()).orElse(null);
        }

        if (payment == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "No payment transaction found for this session"));
        }

        if ("DISBURSED".equalsIgnoreCase(payment.getPaymentReceivingStatus())
                || "PAYMENT_RECEIVED".equalsIgnoreCase(payment.getPaymentReceivingStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Dispute cannot be raised because payout has already been disbursed to mentor"));
        }

        if ("RAISED".equalsIgnoreCase(payment.getDisputeStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "A dispute has already been filed for this session and is currently under review"));
        }

        long now = CommonUtils.getCurrentLongTime();
        String fullReason = request.getReason().trim();
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            fullReason += " - " + request.getDescription().trim();
        }

        payment.setDisputeStatus("RAISED");
        payment.setDisputeReason(fullReason);
        payment.setPaymentReceivingStatus("DISPUTED_ON_HOLD");
        paymentDAO.save(payment);

        log.warn("Dispute raised by learner {} on session {}: {}", currentUser.getEmailAddress(), sessionId, fullReason);

        try {
            notificationService.createAndSendNotification(
                    currentUser,
                    session.getProvider(),
                    "SESSION_DISPUTE_RAISED",
                    session.getSessionId(),
                    "âš ï¸ Learner has raised a dispute for session: " + session.getTopic() + ". Payout is placed on hold pending admin review."
            );
        } catch (Exception e) {
            log.warn("Failed to send dispute notification to mentor: {}", e.getMessage());
        }

        SessionDisputeResponseDTO response = SessionDisputeResponseDTO.builder()
                .paymentId(payment.getPaymentId())
                .sessionId(HashIdUtil.encode(session.getSessionId()))
                .sessionTopic(session.getTopic())
                .disputeStatus("RAISED")
                .paymentReceivingStatus("DISPUTED_ON_HOLD")
                .disputeReason(fullReason)
                .disputeRaisedAt(now)
                .amountOnHold(payment.getNetPayoutAmount() != null ? payment.getNetPayoutAmount() : payment.getPaymentAmount())
                .message("Dispute submitted successfully. Payout has been frozen and our support team will review the session.")
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Session dispute submitted successfully. Payout frozen.", response));
    }
}

