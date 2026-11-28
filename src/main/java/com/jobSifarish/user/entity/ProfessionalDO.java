package com.jobSifarish.user.entity;

import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import com.jobSifarish.user.entity.UserDO;

/*
 * 
 * @author Manish (24/April/2021)
 * 
 */

@Entity
@Table
public class ProfessionalDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long professionalId;
	private String companyName;
	private String designation;
	private Long joinedFrom;
	private Long toDate;
	private String joiningType;
	private String location;

	@Column(length = 3000, nullable = false)
	private String description;

	@OneToMany(mappedBy = "professionalDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
	private List<ProjectDO> projectDOs;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO;

	public Long getProfessionalId() {
		return professionalId;
	}

	public void setProfessionalId(Long professionalId) {
		this.professionalId = professionalId;
	}

	public String getCompanyName() {
		return companyName;
	}

	public void setCompanyName(String companyName) {
		this.companyName = companyName;
	}

	public String getDesignation() {
		return designation;
	}

	public void setDesignation(String designation) {
		this.designation = designation;
	}

	public Long getJoinedFrom() {
		return joinedFrom;
	}

	public void setJoinedFrom(Long joinedFrom) {
		this.joinedFrom = joinedFrom;
	}

	public Long getToDate() {
		return toDate;
	}

	public void setToDate(Long toDate) {
		this.toDate = toDate;
	}

	public String getJoiningType() {
		return joiningType;
	}

	public void setJoiningType(String joiningType) {
		this.joiningType = joiningType;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public List<ProjectDO> getProjectDOs() {
		return projectDOs;
	}

	public void setProjectDOs(List<ProjectDO> projectDOs) {
		this.projectDOs = projectDOs;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public UserDO getUserDO() {
		return userDO;
	}

	public void setUserDO(UserDO userDO) {
		this.userDO = userDO;
	}

	public ProfessionalDO() {

	}

	public ProfessionalDO(Long professionalId, String companyName, String designation, Long joinedFrom, Long toDate,
			String joiningType, String location, List<ProjectDO> projectDOs, String description, UserDO userDO) {
		super();
		this.professionalId = professionalId;
		this.companyName = companyName;
		this.designation = designation;
		this.joinedFrom = joinedFrom;
		this.toDate = toDate;
		this.joiningType = joiningType;
		this.location = location;
		this.projectDOs = projectDOs;
		this.userDO = userDO;
		this.description = description;
	}
}
