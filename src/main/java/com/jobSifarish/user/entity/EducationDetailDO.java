package com.jobSifarish.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.jobSifarish.user.entity.UserDO;

/*
 * 
 * @author Manish (25/August/2020)
 * 
 */

@Table
@Entity
public class EducationDetailDO {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long educationId;

	private String educationType;
	private String schoolName;
	private String scoredMarks;
	private String totalMarks;
	private String boardName;
	private String location;
	private String educationTypeStream;
	private Long sessionStart;
	private Long sessionEnd;

	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO;

	public Long getEducationId() {
		return educationId;
	}

	public void setEducationId(Long educationId) {
		this.educationId = educationId;
	}

	public String getEducationType() {
		return educationType;
	}

	public void setEducationType(String educationType) {
		this.educationType = educationType;
	}

	public String getSchoolName() {
		return schoolName;
	}

	public void setSchoolName(String schoolName) {
		this.schoolName = schoolName;
	}

	public String getScoredMarks() {
		return scoredMarks;
	}

	public void setScoredMarks(String scoredMarks) {
		this.scoredMarks = scoredMarks;
	}

	public String getTotalMarks() {
		return totalMarks;
	}

	public void setTotalMarks(String totalMarks) {
		this.totalMarks = totalMarks;
	}

	public String getBoardName() {
		return boardName;
	}

	public void setBoardName(String boardName) {
		this.boardName = boardName;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public UserDO getUserDO() {
		return userDO;
	}

	public void setUserDO(UserDO userDO) {
		this.userDO = userDO;
	}

	public String getEducationTypeStream() {
		return educationTypeStream;
	}

	public void setEducationTypeStream(String educationTypeStream) {
		this.educationTypeStream = educationTypeStream;
	}

	public Long getSessionStart() {
		return sessionStart;
	}

	public void setSessionStart(Long sessionStart) {
		this.sessionStart = sessionStart;
	}

	public Long getSessionEnd() {
		return sessionEnd;
	}

	public void setSessionEnd(Long sessionEnd) {
		this.sessionEnd = sessionEnd;
	}

	public EducationDetailDO() {

	}

	public EducationDetailDO(Long educationId, String educationType, String schoolName, String scoredMarks,
			String totalMarks, String boardName, String location, String educationTypeStream, Long sessionStart,
			Long sessionEnd, UserDO userDO) {
		super();
		this.educationId = educationId;
		this.educationType = educationType;
		this.schoolName = schoolName;
		this.scoredMarks = scoredMarks;
		this.totalMarks = totalMarks;
		this.boardName = boardName;
		this.location = location;
		this.educationTypeStream = educationTypeStream;
		this.sessionStart = sessionStart;
		this.sessionEnd = sessionEnd;
		this.userDO = userDO;
	}

	@Override
	public String toString() {
		return "EducationDetailDO [educationId=" + educationId + ", educationType=" + educationType + ", schoolName="
				+ schoolName + ", scoredMarks=" + scoredMarks + ", totalMarks=" + totalMarks + ", boardName="
				+ boardName + ", location=" + location + ", educationTypeStream=" + educationTypeStream
				+ ", sessionStart=" + sessionStart + ", sessionEnd=" + sessionEnd + ", userDO=" + userDO + "]";
	}

}
