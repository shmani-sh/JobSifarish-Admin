package com.jobSifarish.contact.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Maps the shared {@code public.contact_us_replydo} table created by JobSifarish Core.
 */
@Entity
@Table(name = "contact_us_replydo")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "contactUsDO")
public class ContactUsReplyDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long contactUsReplyId;

    @Column(length = 2000)
    private String replyMessage;

    private Long replyTime;

    @ManyToOne(fetch = FetchType.LAZY)
    private ContactUsDO contactUsDO;
}
