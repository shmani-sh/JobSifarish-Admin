package com.jobSifarish.service.impl;

import com.jobSifarish.dto.DisputeCountsDTO;
import com.jobSifarish.dto.DisputeItemDTO;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.job.dao.JobReportDAO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobReportDO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.service.DisputeQueueService;
import com.jobSifarish.specification.JobReportSpecifications;
import com.jobSifarish.specification.PaymentSpecifications;
import com.jobSifarish.specification.UserReportSpecifications;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * One queue for every issue users raise: reports on users, reports on jobs, and session payment disputes.
 * Each source keeps its own table (they are written by the user application); this service reads them
 * together, newest first, so moderators work from a single list instead of three screens.
 */
@Service
@RequiredArgsConstructor
public class DisputeQueueServiceImpl implements DisputeQueueService {

    private static final int MAX_WINDOW = 1000;

    private final ReportUserDAO reportUserDAO;
    private final JobReportDAO jobReportDAO;
    private final PaymentDAO paymentDAO;

    @Override
    @Transactional(readOnly = true)
    public Page<DisputeItemDTO> list(String type, String status, int pageNo, int noOfRecords) {
        Set<Type> types = parseTypes(type);
        Boolean open = parseOpen(status);
        Pageable requested = Paging.of(pageNo, noOfRecords, 20, Sort.unsorted());
        int size = requested.getPageSize();
        int window = (requested.getPageNumber() + 1) * size;
        if (window > MAX_WINDOW) {
            throw BusinessException.badRequest("Page too deep for the combined queue; filter by type to page further");
        }

        // fetch the newest `window` rows of each source, merge by time, then cut the requested page
        List<DisputeItemDTO> merged = new ArrayList<>();
        long total = 0;
        PageRequest top = PageRequest.of(0, window);

        if (types.contains(Type.USER_REPORT)) {
            Page<ReportUserDO> rows = reportUserDAO.findAll(Specification.where(UserReportSpecifications.open(open)),
                    top.withSort(Sort.by(Sort.Direction.DESC, "reportTime")));
            total += rows.getTotalElements();
            rows.forEach(r -> merged.add(fromUserReport(r)));
        }
        if (types.contains(Type.JOB_REPORT)) {
            Page<JobReportDO> rows = jobReportDAO.findAll(Specification.where(JobReportSpecifications.open(open)),
                    top.withSort(Sort.by(Sort.Direction.DESC, "reportedTime")));
            total += rows.getTotalElements();
            rows.forEach(r -> merged.add(fromJobReport(r)));
        }
        if (types.contains(Type.SESSION_PAYMENT)) {
            Page<PaymentDO> rows = paymentDAO.findAll(PaymentSpecifications.dispute(open),
                    top.withSort(Sort.by(Sort.Direction.DESC, "paymentTime")));
            total += rows.getTotalElements();
            rows.forEach(p -> merged.add(fromPayment(p)));
        }

        merged.sort(Comparator.comparing((DisputeItemDTO d) -> d.getRaisedAt() == null ? 0L : d.getRaisedAt()).reversed());
        int from = Math.min((int) requested.getOffset(), merged.size());
        int to = Math.min(from + size, merged.size());
        return new PageImpl<>(merged.subList(from, to), requested, total);
    }

    /** Open counts per source, for dashboard badges. */
    @Override
    @Transactional(readOnly = true)
    public DisputeCountsDTO openCounts() {
        return new DisputeCountsDTO(
                reportUserDAO.count(UserReportSpecifications.open(true)),
                jobReportDAO.count(JobReportSpecifications.open(true)),
                paymentDAO.count(PaymentSpecifications.dispute(true)));
    }

    private DisputeItemDTO fromUserReport(ReportUserDO r) {
        UserDO by = r.getReportedByUserDO();
        UserDO against = r.getReportedToUserDO();
        String id = HashIdUtil.encode(r.getReportUserId());
        return DisputeItemDTO.builder()
                .type(Type.USER_REPORT.name())
                .id(id)
                .title("User report" + (r.getReportType() != null ? ": " + r.getReportType() : ""))
                .raisedByName(by != null ? by.getFullName() : null)
                .raisedByEmail(by != null ? by.getEmailAddress() : null)
                .againstName(against != null ? against.getFullName() : null)
                .againstEmail(against != null ? against.getEmailAddress() : null)
                .reason(r.getReportComment())
                .queueStatus(r.getStatus() != null && UserReportSpecifications.OPEN_STATUSES.contains(r.getStatus().toUpperCase(Locale.ROOT)) ? "OPEN" : "CLOSED")
                .sourceStatus(r.getStatus())
                .raisedAt(r.getReportTime())
                .detailEndpoint("/api/admin/reports/" + id)
                .decisionEndpoint("/api/admin/reports/" + id + "/decision")
                .build();
    }

    private DisputeItemDTO fromJobReport(JobReportDO r) {
        UserDO by = r.getJobReportedBy();
        JobDO job = r.getJobDO();
        UserDO poster = job != null ? job.getUserDO() : null;
        String id = HashIdUtil.encode(r.getJobReportId());
        return DisputeItemDTO.builder()
                .type(Type.JOB_REPORT.name())
                .id(id)
                .title("Job report" + (job != null ? ": " + job.getJobTitle() : ""))
                .raisedByName(by != null ? by.getFullName() : null)
                .raisedByEmail(by != null ? by.getEmailAddress() : null)
                .againstName(poster != null ? poster.getFullName() : null)
                .againstEmail(poster != null ? poster.getEmailAddress() : null)
                .reason(r.getComments())
                .queueStatus("ACTIVE".equalsIgnoreCase(r.getStatus()) ? "OPEN" : "CLOSED")
                .sourceStatus(r.getStatus())
                .raisedAt(r.getReportedTime())
                .detailEndpoint("/api/admin/job-reports/" + id)
                .decisionEndpoint("/api/admin/job-reports/" + id + "/decision")
                .build();
    }

    private DisputeItemDTO fromPayment(PaymentDO p) {
        UserDO learner = p.getPaymentByUserDO();
        UserDO mentor = p.getPaymentReceivedUserDO();
        boolean isOpen = p.getDispute() == DisputeStatus.RAISED || p.getEscrowStatus() == EscrowStatus.DISPUTED_ON_HOLD;
        return DisputeItemDTO.builder()
                .type(Type.SESSION_PAYMENT.name())
                .id(String.valueOf(p.getPaymentId()))
                .title("Session payment dispute")
                .raisedByName(learner != null ? learner.getFullName() : null)
                .raisedByEmail(learner != null ? learner.getEmailAddress() : null)
                .againstName(mentor != null ? mentor.getFullName() : null)
                .againstEmail(mentor != null ? mentor.getEmailAddress() : null)
                .reason(p.getDisputeReason())
                .queueStatus(isOpen ? "OPEN" : "CLOSED")
                .sourceStatus(p.getDispute().name())
                .raisedAt(p.getPaymentTime())
                .amount(p.getPaymentAmount())
                .detailEndpoint("/api/admin/payment/transactions/" + p.getPaymentId())
                .decisionEndpoint("/api/admin/payment/disputes/" + p.getPaymentId() + "/resolve")
                .build();
    }

    private static Set<Type> parseTypes(String type) {
        if (type == null || type.isBlank() || "ALL".equalsIgnoreCase(type.trim())) {
            return EnumSet.allOf(Type.class);
        }
        try {
            return EnumSet.of(Type.valueOf(type.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid type '" + type + "'. Allowed: ALL, USER_REPORT, JOB_REPORT, SESSION_PAYMENT");
        }
    }

    private static Boolean parseOpen(String status) {
        if (status == null || status.isBlank() || "OPEN".equalsIgnoreCase(status.trim())) return true;
        if ("CLOSED".equalsIgnoreCase(status.trim())) return false;
        if ("ALL".equalsIgnoreCase(status.trim())) return null;
        throw BusinessException.badRequest("Invalid status '" + status + "'. Allowed: OPEN, CLOSED, ALL");
    }
}
