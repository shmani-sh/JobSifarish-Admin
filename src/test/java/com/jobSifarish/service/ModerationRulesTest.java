package com.jobSifarish.service;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.service.impl.MentorVerificationAdminServiceImpl;
import com.jobSifarish.service.impl.ReportModerationServiceImpl;
import com.jobSifarish.service.impl.SessionAdminServiceImpl;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.ReportDiscussionDAO;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ModerationRulesTest {

    static UserDO user(long id, Role role) {
        UserDO u = new UserDO();
        u.setUserId(id);
        u.setEmailAddress("user" + id + "@example.com");
        u.setUserRole(role);
        return u;
    }

    static AdminUserModel adminUser(long id, AdminRole role) {
        return AdminUserModel.builder()
                .adminId(id)
                .emailAddress("admin" + id + "@example.com")
                .fullName("Admin " + id)
                .password("encoded")
                .role(role)
                .isActive(true)
                .build();
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @MockitoSettings(strictness = Strictness.LENIENT)
    class Reports {
        @Mock ReportUserDAO reportUserDAO;
        @Mock ReportDiscussionDAO reportDiscussionDAO;
        @Mock UserRatingDAO userRatingDAO;
        @Mock AccountModerationService accountModerationService;
        @Mock CurrentAdmin currentAdmin;
        @Mock AdminAuditService audit;
        @Mock NotificationEventPublisher notifications;
        @InjectMocks ReportModerationServiceImpl service;

        @Test
        void invalidDecisionChangesNothing() {
            ReportUserDO report = ReportUserDO.builder().reportUserId(7L).status("ACTIVE").build();
            when(reportUserDAO.findById(7L)).thenReturn(Optional.of(report));

            assertThatThrownBy(() -> service.decideReport("7", new ReportDecisionRequestDTO("XYZ", "remarks")))
                    .isInstanceOf(BusinessException.class);
            assertThat(report.getStatus()).isEqualTo("ACTIVE");
            assertThat(report.getResolutionAction()).isNull();
            verify(reportUserDAO, never()).save(any());
        }

        @Test
        void closedReportCannotBeDecidedAgain() {
            ReportUserDO report = ReportUserDO.builder().reportUserId(7L).status("WITHDRAWN").build();
            when(reportUserDAO.findById(7L)).thenReturn(Optional.of(report));

            assertThatThrownBy(() -> service.decideReport("7", new ReportDecisionRequestDTO("RESOLVE", "remarks")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Only ACTIVE");
        }

        @Test
        void decisionRecordsTheRealAdmin() {
            AdminUserModel admin = adminUser(1, AdminRole.ADMIN);
            when(currentAdmin.get()).thenReturn(admin);
            ReportUserDO report = ReportUserDO.builder().reportUserId(7L).status("ACTIVE").build();
            when(reportUserDAO.findById(7L)).thenReturn(Optional.of(report));

            service.decideReport("7", new ReportDecisionRequestDTO("dismiss", "Not a violation"));

            assertThat(report.getStatus()).isEqualTo("DISMISSED");
            assertThat(report.getResolvedBy()).isEqualTo(admin.getEmailAddress());
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @MockitoSettings(strictness = Strictness.LENIENT)
    class MentorVerification {
        @Mock RequestedUserForLiveSessionApprovalDAO approvalDAO;
        @Mock UserDAO userDAO;
        @Mock SessionAdminService sessionAdminService;
        @Mock CurrentAdmin currentAdmin;
        @Mock AdminAuditService audit;
        @Mock NotificationEventPublisher notifications;
        @InjectMocks MentorVerificationAdminServiceImpl service;

        @Test
        void encodedRequestIdIsResolvedAsARequestNotAUser() {
            UserDO applicant = user(99, Role.USER);
            RequestedUserForLiveSessionApprovalDO request = RequestedUserForLiveSessionApprovalDO.builder()
                    .requestedId(5L).requestedUserDO(applicant).proposedRatePerMinute(20.0).build();
            when(approvalDAO.findById(5L)).thenReturn(Optional.of(request));
            when(currentAdmin.get()).thenReturn(adminUser(1, AdminRole.ADMIN));

            service.decide(HashIdUtil.encode(5L), new MentorVerificationDecisionRequestDTO(true, "ok", null));

            verify(approvalDAO, never()).findByRequestedUserDO_UserId(any());
            assertThat(request.getStatus()).isEqualTo("APPROVED");
            assertThat(applicant.isMentorVerified()).isTrue();
            assertThat(applicant.getSessionRatePerMinute()).isEqualTo(20.0); // proposed rate applied
        }

        @Test
        void alreadyDecidedRequestCannotBeFlipped() {
            RequestedUserForLiveSessionApprovalDO request = RequestedUserForLiveSessionApprovalDO.builder()
                    .requestedId(5L).requestedUserDO(user(99, Role.USER)).status("APPROVED").build();
            when(approvalDAO.findById(5L)).thenReturn(Optional.of(request));

            assertThatThrownBy(() -> service.decide("5", new MentorVerificationDecisionRequestDTO(false, "no", null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("revoke");
        }

        @Test
        void rejectionNeedsRemarks() {
            RequestedUserForLiveSessionApprovalDO request = RequestedUserForLiveSessionApprovalDO.builder()
                    .requestedId(5L).requestedUserDO(user(99, Role.USER)).build();
            when(approvalDAO.findById(5L)).thenReturn(Optional.of(request));

            assertThatThrownBy(() -> service.decide("5", new MentorVerificationDecisionRequestDTO(false, " ", null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Remarks");
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @MockitoSettings(strictness = Strictness.LENIENT)
    class Sessions {
        @Mock LiveSessionDAO liveSessionDAO;
        @Mock PaymentAdminService paymentAdminService;
        @Mock AdminAuditService audit;
        @Mock NotificationEventPublisher notifications;
        @InjectMocks SessionAdminServiceImpl service;

        private LiveSessionDO session(SessionStatus status) {
            LiveSessionDO s = LiveSessionDO.builder().sessionId(3L).topic("Career").status(status)
                    .scheduledStartTime(System.currentTimeMillis() - 1000).totalAmount(500.0).build();
            when(liveSessionDAO.findById(3L)).thenReturn(Optional.of(s));
            return s;
        }

        @Test
        void completedSessionCannotBeCancelled() {
            session(SessionStatus.COMPLETED);
            assertThatThrownBy(() -> service.updateSessionStatus("3", new SessionStatusUpdateDTO("CANCELLED", "x")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Only open sessions");
        }

        @Test
        void expiredSessionCannotBeCancelledOrCompleted() {
            session(SessionStatus.EXPIRED);
            assertThatThrownBy(() -> service.updateSessionStatus("3", new SessionStatusUpdateDTO("CANCELLED", "x")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Only open sessions");
            assertThatThrownBy(() -> service.updateSessionStatus("3", new SessionStatusUpdateDTO("COMPLETED", "x")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Only CONFIRMED");
        }

        @Test
        void cancellingAPaidSessionRefundsIt() {
            LiveSessionDO s = session(SessionStatus.CONFIRMED);
            when(paymentAdminService.refundForCancelledSession(any(), any())).thenReturn(true);

            service.updateSessionStatus("3", new SessionStatusUpdateDTO("CANCELLED", "Mentor unavailable"));

            assertThat(s.getStatus()).isEqualTo(SessionStatus.CANCELLED);
            assertThat(s.getCancellationReason()).contains("Mentor unavailable");
            verify(paymentAdminService).refundForCancelledSession(eq(s), any());
        }

        @Test
        void sessionWhosePayoutWasReleasedCannotBeCancelled() {
            LiveSessionDO s = session(SessionStatus.CONFIRMED);
            PaymentDO p = new PaymentDO();
            p.setEscrowStatus(EscrowStatus.DISBURSED);
            s.setPayment(p);
            assertThatThrownBy(() -> service.updateSessionStatus("3", new SessionStatusUpdateDTO("CANCELLED", "x")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("already released");
        }

        @Test
        void onlyConfirmedPaidSessionsCanBeCompleted() {
            session(SessionStatus.REQUESTED);
            assertThatThrownBy(() -> service.updateSessionStatus("3", new SessionStatusUpdateDTO("COMPLETED", "x")))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Only CONFIRMED");
        }

        @Test
        void unknownStatusFilterIsRejectedInsteadOfReturningEverything() {
            assertThatThrownBy(() -> service.getSessions(null, "IN_PROGRESS", 1, 10))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Invalid status filter");
        }

        private static <T> T eq(T value) {
            return org.mockito.ArgumentMatchers.eq(value);
        }
    }
}
