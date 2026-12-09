package com.jobSifarish.contact.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

/**
 * Maps the shared {@code public.contact_usdo} table created by JobSifarish Core.
 */
@Entity
@Table(name = "contact_usdo")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "contactUsReplyDO")
public class ContactUsDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long contactUsId;

    private String fullName;
    private String emailAddress;
    private String contactNo;
    private String subject;

    @Column(length = 2000)
    private String query;

    private Long createTime;

    @OneToMany(mappedBy = "contactUsDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<ContactUsReplyDO> contactUsReplyDO;
}
