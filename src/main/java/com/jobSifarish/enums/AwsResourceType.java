package com.jobSifarish.enums;

public enum AwsResourceType {
	COVER_IMAGE("cover_image"), DOCUMENTS("documents"), PROFILE_IMAGE("profile_image"), VIDEO("video");

	String displayName;

	private AwsResourceType(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}
}
