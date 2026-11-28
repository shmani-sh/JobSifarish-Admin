package com.jobSifarish.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.jobSifarish.user.entity.UserDO;

@Entity
@Table
public class VideoDO {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;
	private String videoURL;
	private Long date;
	private boolean isAprroved;
	private String videoCategory;
	private String videoSubCategory;
	private String title;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY)
	private UserDO userDO;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getVideoURL() {
		return videoURL;
	}

	public void setVideoURL(String videoURL) {
		this.videoURL = videoURL;
	}

	public Long getUploadDate() {
		return date;
	}

	public void setUploadDate(Long uploadDate) {
		this.date = uploadDate;
	}

	public boolean isAprroved() {
		return isAprroved;
	}

	public void setAprroved(boolean isAprroved) {
		this.isAprroved = isAprroved;
	}

	public String getVideoCategory() {
		return videoCategory;
	}

	public void setVideoCategory(String videoCategory) {
		this.videoCategory = videoCategory;
	}

	public String getVideoSubCategory() {
		return videoSubCategory;
	}

	public void setVideoSubCategory(String videoSubCategory) {
		this.videoSubCategory = videoSubCategory;
	}

	public UserDO getUserDO() {
		return userDO;
	}

	public void setUserDO(UserDO userDO) {
		this.userDO = userDO;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public VideoDO() {

	}

	public VideoDO(Long id, String videoURL, Long date, boolean isAprroved, String videoCategory,
			String videoSubCategory, String title, UserDO userDO) {
		super();
		this.id = id;
		this.videoURL = videoURL;
		this.date = date;
		this.isAprroved = isAprroved;
		this.videoCategory = videoCategory;
		this.videoSubCategory = videoSubCategory;
		this.title = title;
		this.userDO = userDO;
	}

	@Override
	public String toString() {
		return "VideoDO [id=" + id + ", videoURL=" + videoURL + ", date=" + date + ", isAprroved=" + isAprroved
				+ ", videoCategory=" + videoCategory + ", videoSubCategory=" + videoSubCategory + ", title=" + title
				+ ", userDO=" + userDO + "]";
	}

}
