package com.jobSifarish.contact.dao;

import com.jobSifarish.contact.entity.ContactUsReplyDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ContactUsReplyDAO extends JpaRepository<ContactUsReplyDO, Long> {

    List<ContactUsReplyDO> findByContactUsDOContactUsIdOrderByReplyTimeAscContactUsReplyIdAsc(Long contactUsId);

    long countByContactUsDOContactUsId(Long contactUsId);

    @Query("SELECT r.contactUsDO.contactUsId, COUNT(r), MAX(r.replyTime) " +
           "FROM ContactUsReplyDO r " +
           "WHERE r.contactUsDO.contactUsId IN :inquiryIds " +
           "GROUP BY r.contactUsDO.contactUsId")
    List<Object[]> summarizeByInquiryIds(@Param("inquiryIds") Collection<Long> inquiryIds);
}
