package com.jobSifarish.user.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/*
 *
 * @author Manish (24/April/2021)
 *
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table
@Entity
public class ProjectDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long projectId;
    private String projectName;
    private Long fromDate;
    private Long toDate;

    @Column(name = "discription", length = 3000, nullable = false)
    private String description;
    private String techUsed;
    private String projectProdUrl;
    private String rolePlayed;

    @ManyToOne(fetch = FetchType.LAZY)
    private ProfessionalDO professionalDO;

    public String getDiscription() {
        return description;
    }

    public void setDiscription(String discription) {
        this.description = discription;
    }
}
