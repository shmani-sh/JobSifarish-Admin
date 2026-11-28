package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class UserSearchRequest {

	private String searchText;

	@JsonAlias("page_no")
	private int pageNo;

	@JsonAlias("no_of_records")
	private int noOfRecords;

	public UserSearchRequest() {
		super();
	}

	public UserSearchRequest(String searchText, int pageNo, int noOfRecords) {
		super();
		this.searchText = searchText;
		this.pageNo = pageNo;
		this.noOfRecords = noOfRecords;
	}

	public String getSearchText() {
		return searchText;
	}

	public void setSearchText(String searchText) {
		this.searchText = searchText;
	}

	public int getPageNo() {
		return pageNo;
	}

	public void setPageNo(int pageNo) {
		this.pageNo = pageNo;
	}

	// Legacy getter & setter aliases for backward compatibility
	public int getPage_no() {
		return pageNo;
	}

	public void setPage_no(int page_no) {
		this.pageNo = page_no;
	}

	public int getNoOfRecords() {
		return noOfRecords;
	}

	public void setNoOfRecords(int noOfRecords) {
		this.noOfRecords = noOfRecords;
	}

	public int getNo_of_records() {
		return noOfRecords;
	}

	public void setNo_of_records(int no_of_records) {
		this.noOfRecords = no_of_records;
	}

	@Override
	public String toString() {
		return "UserSearchRequest [name=" + searchText + ", pageNo=" + pageNo + ", noOfRecords=" + noOfRecords + "]";
	}
}
