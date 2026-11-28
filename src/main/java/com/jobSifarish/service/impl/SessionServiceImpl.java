package com.jobSifarish.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.service.SessionService;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.util.HashIdUtil;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionServiceImpl implements SessionService {

    private final LiveSessionDAO liveSessionDAO;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PlatformSessionSummaryDTO>>> getSessions(
            String query, String status, int pageNo, int noOfRecords) {
        try {
            int page = Math.max(0, pageNo - 1);
            int size = (noOfRecords < 1 || noOfRecords > 100) ? 10 : noOfRecords;
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledStartTime"));

            Specification<LiveSessionDO> spec = (root, q, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                if (query != null && !query.trim().isEmpty()) {
                    String pattern = "%" + query.trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("topic")), pattern),
                            cb.like(cb.lower(root.get("provider").get("fullName")), pattern),
                            cb.like(cb.lower(root.get("provider").get("emailAddress")), pattern),
                            cb.like(cb.lower(root.get("learner").get("fullName")), pattern),
                            cb.like(cb.lower(root.get("learner").get("emailAddress")), pattern)
                    ));
                }
                if (status != null && !status.equalsIgnoreCase("ALL")) {
                    try {
                        predicates.add(cb.equal(root.get("status"), SessionStatus.valueOf(status.toUpperCase())));
                    } catch (Exception ignored) {
                    }
                }
                return cb.and(predicates.toArray(new Predicate[0]));
            };

            Page<LiveSessionDO> sessionPage = liveSessionDAO.findAll(spec, pageable);
            List<PlatformSessionSummaryDTO> items = sessionPage.getContent().stream()
                    .map(this::mapToDTO)
                    .collect(Collectors.toList());

            PageMetadata pageMeta = PageMetadata.builder()
                    .pageNo(pageNo)
                    .noOfRecords(size)
                    .totalRecords(sessionPage.getTotalElements())
                    .totalPages(sessionPage.getTotalPages())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Sessions fetched successfully", items, pageMeta));
        } catch (Exception e) {
            log.error("Error fetching sessions: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error fetching sessions: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> getSessionDetail(String sessionId) {
        try {
            Long numericId = HashIdUtil.decodeOrParse(sessionId);
            if (numericId == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid Session ID format"));
            }
            LiveSessionDO session = liveSessionDAO.findById(numericId).orElse(null);
            if (session == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
            }
            return ResponseEntity.ok(ApiResponse.success(200, "Session retrieved successfully", mapToDTO(session)));
        } catch (Exception e) {
            log.error("Error retrieving session {}: ", sessionId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving session: " + e.getMessage()));
        }
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> updateSessionStatus(
            String sessionId, SessionStatusUpdateDTO request) {
        try {
            Long numericId = HashIdUtil.decodeOrParse(sessionId);
            if (numericId == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid Session ID format"));
            }
            LiveSessionDO session = liveSessionDAO.findById(numericId).orElse(null);
            if (session == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Session not found"));
            }

            SessionStatus targetStatus = SessionStatus.valueOf(request.getStatus().toUpperCase());
            session.setStatus(targetStatus);
            liveSessionDAO.save(session);

            log.info("Session {} status updated to {} by admin. Remarks: {}", sessionId, targetStatus, request.getRemarks());
            return ResponseEntity.ok(ApiResponse.success(200, "Session status updated successfully to " + targetStatus, mapToDTO(session)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid status: " + request.getStatus()));
        } catch (Exception e) {
            log.error("Error updating session {}: ", sessionId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error updating session: " + e.getMessage()));
        }
    }

    private PlatformSessionSummaryDTO mapToDTO(LiveSessionDO s) {
        return PlatformSessionSummaryDTO.builder()
                .sessionId(HashIdUtil.encode(s.getSessionId()))
                .topic(s.getTopic())
                .status(s.getStatus() != null ? s.getStatus().name() : "SCHEDULED")
                .scheduledStartTime(s.getScheduledStartTime())
                .scheduledEndTime(s.getScheduledEndTime())
                .durationMinutes(s.getDurationMinutes())
                .meetingUrl(s.getMeetingUrl())
                .amount(s.getPayment() != null ? s.getPayment().getPaymentAmount() : null)
                .paymentStatus(s.getPayment() != null ? s.getPayment().getPaymentStatus() : null)
                .mentorUserId(s.getProvider() != null ? HashIdUtil.encode(s.getProvider().getUserId()) : null)
                .mentorName(s.getProvider() != null ? s.getProvider().getFullName() : null)
                .mentorEmail(s.getProvider() != null ? s.getProvider().getEmailAddress() : null)
                .learnerUserId(s.getLearner() != null ? HashIdUtil.encode(s.getLearner().getUserId()) : null)
                .learnerName(s.getLearner() != null ? s.getLearner().getFullName() : null)
                .learnerEmail(s.getLearner() != null ? s.getLearner().getEmailAddress() : null)
                .ratingValue(s.getRatingValue())
                .reviewComment(s.getReviewComment())
                .build();
    }
}
