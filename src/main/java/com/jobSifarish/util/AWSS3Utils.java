package com.jobSifarish.util;

import java.io.FileNotFoundException;
import java.net.URL;
import java.util.Date;
import java.util.ResourceBundle;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.amazonaws.ClientConfiguration;
import com.amazonaws.HttpMethod;
import com.amazonaws.Protocol;
import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.model.DeleteObjectRequest;
import com.amazonaws.services.s3.model.GeneratePresignedUrlRequest;
import com.jobSifarish.enums.AwsResourceType;
import com.jobSifarish.shared.constant.Constants;

public class AWSS3Utils {
	private static Logger logger = LoggerFactory.getLogger(AWSS3Utils.class);

	public static String getProperty(String key, String fallback) {
		try {
			ResourceBundle resourceBundle = CommonUtils.getResourceBundle(Constants.APPLICATION_PROPERTIES_FILE);
			if (resourceBundle != null && resourceBundle.containsKey(key)) {
				String val = resourceBundle.getString(key);
				if (val != null && val.startsWith("${") && val.endsWith("}")) {
					String inner = val.substring(2, val.length() - 1);
					int colonIdx = inner.indexOf(':');
					String envKey = colonIdx != -1 ? inner.substring(0, colonIdx) : inner;
					String defaultVal = colonIdx != -1 ? inner.substring(colonIdx + 1) : fallback;
					String envVal = System.getenv(envKey);
					if (envVal == null || envVal.trim().isEmpty()) {
						envVal = System.getProperty(envKey);
					}
					return (envVal != null && !envVal.trim().isEmpty()) ? envVal : defaultVal;
				}
				return val;
			}
		} catch (Exception e) {
			logger.warn("Could not read property {}: {}", key, e.getMessage());
		}
		return fallback;
	}

	// One thread-safe client for the whole application. Building a client per signed URL (one per row of
	// every user list) created connection pools and credential chains thousands of times per minute.
	private static volatile AmazonS3 cachedClient;
	private static volatile boolean credentialsMissing;

	public static AmazonS3 getS3Client() {
		AmazonS3 client = cachedClient;
		if (client != null || credentialsMissing) {
			return client;
		}
		synchronized (AWSS3Utils.class) {
			if (cachedClient != null || credentialsMissing) {
				return cachedClient;
			}
			try {
				String accessKey = getProperty(Constants.AWS_S3_ACCESS_KEY, System.getenv("AWS_S3_ACCESS_KEY"));
				String secretKey = getProperty(Constants.AWS_S3_SECRET_KEY, System.getenv("AWS_S3_SECRET_KEY"));
				if (accessKey == null || secretKey == null || accessKey.trim().isEmpty() || secretKey.trim().isEmpty()) {
					logger.warn("AWS S3 access credentials not configured. S3 client unavailable.");
					credentialsMissing = true;
					return null;
				}
				AWSCredentials credentials = new BasicAWSCredentials(accessKey, secretKey);
				cachedClient = AmazonS3ClientBuilder.standard()
						.withCredentials(new AWSStaticCredentialsProvider(credentials))
						.withRegion(Regions.AP_SOUTH_1)
						.build();
			} catch (Exception e) {
				logger.error("Error while creating S3 client: {}", e.getMessage());
			}
			return cachedClient;
		}
	}

	public static String generateFileUploadUrl(String fullpath) throws Exception {
		AmazonS3 amazonS3 = getS3Client();
		if (amazonS3 == null) {
			return null;
		}

		int accessTime = 120;
		try {
			String accessTimeStr = getProperty(Constants.AWS_S3_RESOURCE_ACCESS_TIME, "120");
			accessTime = Integer.parseInt(accessTimeStr);
		} catch (Exception ignored) {}

		Date expiration = new Date();
		long expTimeMillis = expiration.getTime() + (1000L * 60 * accessTime);
		expiration.setTime(expTimeMillis);

		String bucketName = getProperty(Constants.AWS_S3_BUCKET_NAME, "jobsifarish");
		logger.debug("Generating uploading URL for path > {}", fullpath);
		GeneratePresignedUrlRequest generatePresignedUrlRequest = new GeneratePresignedUrlRequest(
				bucketName, fullpath).withMethod(HttpMethod.PUT)
						.withExpiration(expiration);

		URL url = amazonS3.generatePresignedUrl(generatePresignedUrlRequest);
		return url != null ? url.toString() : null;
	}

	public static String generateFilePath(AwsResourceType awsResourceType, String userId, String fileName)
			throws Exception {
		try {
			return Constants.USER + "/" + userId + "/" + awsResourceType.name() + "/" + fileName;
		} catch (Exception e) {
			logger.error("Error in getting file path ", e);
			throw new Exception(Constants.MSG_ERROR_IN_GENERATING_RELATIVE_PATH);
		}
	}

	public static boolean isFileExists(String fullpath) {
		try {
			AmazonS3 amazonS3 = getS3Client();
			String bucketName = getProperty(Constants.AWS_S3_BUCKET_NAME, "jobsifarish");
			if (amazonS3 != null && amazonS3.doesObjectExist(bucketName, fullpath)) {
				return true;
			}
		} catch (Exception e) {
			logger.warn("Error checking if file exists on S3: {}", e.getMessage());
		}
		return false;
	}

	public static void deleteFile(String fullpath) throws Exception {
		AmazonS3 amazonS3 = getS3Client();
		String bucketName = getProperty(Constants.AWS_S3_BUCKET_NAME, "jobsifarish");

		if (amazonS3 != null && amazonS3.doesObjectExist(bucketName, fullpath)) {
			amazonS3.deleteObject(new DeleteObjectRequest(bucketName, fullpath));
		} else {
			throw new FileNotFoundException("File Not Available: " + fullpath);
		}
	}

	public static String getS3DownloadUrl(String fullpath) throws Exception {
		String downLoadUrl = null;
		if (fullpath != null && !fullpath.trim().isEmpty()) {
			fullpath = fullpath.trim();
			// If already a full HTTP/HTTPS URL (e.g. Google OAuth photo or CDN), return directly
			if (fullpath.startsWith("http://") || fullpath.startsWith("https://")) {
				return fullpath;
			}

			AmazonS3 amazonS3 = getS3Client();
			if (amazonS3 != null) {
				int accessTime = 120;
				try {
					String accessTimeStr = getProperty(Constants.AWS_S3_RESOURCE_ACCESS_TIME, "120");
					accessTime = Integer.parseInt(accessTimeStr);
				} catch (Exception ignored) {}

				Date expiration = new Date();
				long expTimeMillis = expiration.getTime() + (1000L * 60 * accessTime);
				expiration.setTime(expTimeMillis);

				String bucketName = getProperty(Constants.AWS_S3_BUCKET_NAME, "jobsifarish");
				logger.debug("Generating file download URL for path > {}", fullpath);
				GeneratePresignedUrlRequest generatePresignedUrlRequest = new GeneratePresignedUrlRequest(
						bucketName, fullpath).withMethod(HttpMethod.GET)
								.withExpiration(expiration);
				URL url = amazonS3.generatePresignedUrl(generatePresignedUrlRequest);
				if (url != null) {
					downLoadUrl = url.toString();
				}
			}
		}
		return downLoadUrl;
	}

	public static String uploadFile(String fullpath, java.io.InputStream inputStream, com.amazonaws.services.s3.model.ObjectMetadata metadata) {
		try {
			AmazonS3 amazonS3 = getS3Client();
			if (amazonS3 != null) {
				String bucketName = getProperty(Constants.AWS_S3_BUCKET_NAME, "jobsifarish");
				amazonS3.putObject(bucketName, fullpath, inputStream, metadata);
				return fullpath;
			}
		} catch (Exception e) {
			logger.warn("S3 upload encountered an error or not configured: {}", e.getMessage());
		}
		return fullpath;
	}
}
