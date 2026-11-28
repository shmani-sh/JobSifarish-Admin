package com.jobSifarish.service.impl;

import com.jobSifarish.service.FileUploadService;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.amazonaws.AmazonServiceException;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.service.UserCacheService;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.enums.AwsResourceType;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.util.AWSS3Utils;

@Service
public class FileUploadServiceImpl implements FileUploadService {

	private static Logger logger = LoggerFactory.getLogger(FileUploadServiceImpl.class);

	@Autowired
	private UserDAO userDAO;

	@Autowired(required = false)
	private UserCacheService userCacheService;


	private String extractFileName(JSONObject requestObject) {
		if (requestObject.has(Constants.FILE_NAME)) {
			return requestObject.getString(Constants.FILE_NAME);
		}
		if (requestObject.has("fileName")) {
			return requestObject.getString("fileName");
		}
		return null;
	}

	public ResponseEntity<String> uploadProfilePicture(String requestBody, HttpServletRequest request)
			throws Exception {

		JSONObject jsonObject = new JSONObject();
		try {

			UserDO userDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());
			if (userDO == null) {
				throw new Exception("User Not Available");
			}

			JSONObject requestObject = new JSONObject(requestBody);

			String filePath = null;
			if (userDO.getProfileImageUrl() != null && userDO.getProfileImageUrl().length() > 0) {
				filePath = userDO.getProfileImageUrl();
				try {
					AWSS3Utils.deleteFile(filePath);
				} catch (Exception deleteException) {
					logger.warn("Could not delete previous profile picture from S3: {}", deleteException.getMessage());
				}
			}

			String fileName = extractFileName(requestObject);
			if (fileName == null || fileName.trim().isEmpty()) {
				throw new IllegalArgumentException("fileName (or file_name) is required in request body");
			}

			filePath = AWSS3Utils.generateFilePath(AwsResourceType.PROFILE_IMAGE, userDO.getUserId() + "", fileName.trim());

			String uploadUrl = AWSS3Utils.generateFileUploadUrl(filePath);

			jsonObject.put(Constants.FILE_UPLOAD_URL, uploadUrl);

			try {
				String downloadUrl = AWSS3Utils.getS3DownloadUrl(filePath);
				jsonObject.put(Constants.FILE_DOWNLOAD_URL, downloadUrl);
			} catch (Exception ex) {
				logger.warn("Could not generate download URL for profile picture: {}", ex.getMessage());
			}

			userDO.setProfileImageUrl(filePath);

			userDAO.updateProfileImagePath(userDO.getUserId(), filePath);
			if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());

			jsonObject.put(Constants.STATUS, HttpStatus.OK);
			jsonObject.put(Constants.MESSAGE, "Profile picture upload URL generated successfully");

		} catch (final AmazonServiceException ex) {
			logger.error("Message  >>  " + ex.getMessage());
			logger.error("Error Message  >>  " + ex.getErrorMessage());
			jsonObject.put(Constants.E_MESSAGE, ex.getErrorMessage());
			return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.INTERNAL_SERVER_ERROR);
		} catch (Exception e) {
			jsonObject.put(Constants.E_MESSAGE, e.getMessage());
			return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.INTERNAL_SERVER_ERROR);
		}
		return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.OK);
	}

	public ResponseEntity<String> uploadCoverImageImage(String requestBody, HttpServletRequest request)
			throws Exception {

		JSONObject jsonObject = new JSONObject();
		try {

			UserDO userDO = userDAO.findByEmailAddressVerified(request.getUserPrincipal().getName());
			if (userDO == null) {
				throw new Exception("User Not Available");
			}

			JSONObject requestObject = new JSONObject(requestBody);

			String filePath = null;
			if (userDO.getCoverImageUrl() != null && userDO.getCoverImageUrl().length() > 0) {
				filePath = userDO.getCoverImageUrl();
				try {
					AWSS3Utils.deleteFile(filePath);
				} catch (Exception deleteException) {
					logger.warn("Could not delete previous cover image from S3: {}", deleteException.getMessage());
				}
			}

			String fileName = extractFileName(requestObject);
			if (fileName == null || fileName.trim().isEmpty()) {
				throw new IllegalArgumentException("fileName (or file_name) is required in request body");
			}

			filePath = AWSS3Utils.generateFilePath(AwsResourceType.COVER_IMAGE, userDO.getUserId() + "", fileName.trim());

			String uploadUrl = AWSS3Utils.generateFileUploadUrl(filePath);
			jsonObject.put(Constants.FILE_UPLOAD_URL, uploadUrl);

			try {
				String downloadUrl = AWSS3Utils.getS3DownloadUrl(filePath);
				jsonObject.put(Constants.FILE_DOWNLOAD_URL, downloadUrl);
			} catch (Exception ex) {
				logger.warn("Could not generate download URL for cover image: {}", ex.getMessage());
			}

			userDO.setCoverImageUrl(filePath);

			userDAO.updateCoverImagePath(userDO.getUserId(), filePath);
			if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());

			jsonObject.put(Constants.STATUS, HttpStatus.OK);
			jsonObject.put(Constants.MESSAGE, "Cover image upload URL generated successfully");

		} catch (final AmazonServiceException ex) {
			logger.error("Message  >>  " + ex.getMessage());
			logger.error("Error Message  >>  " + ex.getErrorMessage());
			jsonObject.put(Constants.E_MESSAGE, ex.getErrorMessage());
			return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.INTERNAL_SERVER_ERROR);
		} catch (Exception e) {
			jsonObject.put(Constants.E_MESSAGE, e.getMessage());
			return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.INTERNAL_SERVER_ERROR);
		}
		return new ResponseEntity<String>(jsonObject.toString(), HttpStatus.OK);
	}

}
