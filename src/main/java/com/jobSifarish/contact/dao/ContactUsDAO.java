package com.jobSifarish.contact.dao;

import com.jobSifarish.contact.entity.ContactUsDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ContactUsDAO extends JpaRepository<ContactUsDO, Long>, JpaSpecificationExecutor<ContactUsDO> {
}
