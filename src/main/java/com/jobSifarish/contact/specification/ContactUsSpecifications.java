package com.jobSifarish.contact.specification;

import com.jobSifarish.contact.entity.ContactUsDO;
import com.jobSifarish.specification.SpecificationSupport;
import org.springframework.data.jpa.domain.Specification;

/**
 * Query specifications for {@link ContactUsDO}.
 */
public final class ContactUsSpecifications {

    private ContactUsSpecifications() {
    }

    public static Specification<ContactUsDO> matching(String query, Boolean replied) {
        return Specification.allOf(keyword(query), replied(replied));
    }

    public static Specification<ContactUsDO> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return (root, q, cb) -> SpecificationSupport.anyContainsIgnoreCase(
                cb,
                keyword,
                root.get("fullName"),
                root.get("emailAddress"),
                root.get("contactNo"),
                root.get("subject"),
                root.get("query"));
    }

    public static Specification<ContactUsDO> replied(Boolean replied) {
        if (replied == null) {
            return null;
        }
        return (root, q, cb) -> replied
                ? cb.isNotEmpty(root.get("contactUsReplyDO"))
                : cb.isEmpty(root.get("contactUsReplyDO"));
    }
}
