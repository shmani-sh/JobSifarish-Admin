package com.jobSifarish.specification;

import com.jobSifarish.specification.criteria.MentorRequestCriteria;
import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.criteria.Join;
import org.springframework.data.jpa.domain.Specification;

import static com.jobSifarish.specification.SpecificationSupport.anyContainsIgnoreCase;
import static com.jobSifarish.specification.SpecificationSupport.equalsIgnoreCase;

/** Query building for {@link RequestedUserForLiveSessionApprovalDO} (mentor verification requests). */
public final class MentorRequestSpecifications {

    private MentorRequestSpecifications() {
    }

    public static Specification<RequestedUserForLiveSessionApprovalDO> matching(MentorRequestCriteria c) {
        return Specification.allOf(
                keyword(c.keyword()),
                status(c.status()));
    }

    /** Applicant name, email, phone, headline or city contains the keyword. */
    public static Specification<RequestedUserForLiveSessionApprovalDO> keyword(String keyword) {
        if (keyword == null) return null;
        return (root, q, cb) -> {
            Join<RequestedUserForLiveSessionApprovalDO, UserDO> user = root.join("requestedUserDO");
            return anyContainsIgnoreCase(cb, keyword,
                    user.get("fullName"), user.get("emailAddress"), user.get("mobileNumber"),
                    user.get("jobProfileName"), user.get("city"));
        };
    }

    public static Specification<RequestedUserForLiveSessionApprovalDO> status(String upperCaseStatus) {
        return upperCaseStatus == null ? null : (root, q, cb) -> equalsIgnoreCase(cb, root.get("status"), upperCaseStatus);
    }
}
