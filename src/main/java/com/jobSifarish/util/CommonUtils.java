package com.jobSifarish.util;

import java.math.BigInteger;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import com.jobSifarish.user.entity.AchievementDO;
import com.jobSifarish.user.entity.EducationDetailDO;
import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.user.entity.ProjectDO;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobTypeDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.shared.constant.Constants;

/*
 * @Author Manish
 * @ 12/March/2021
 * */
public class CommonUtils {

	public static ResponseEntity<String> getResponseJsonAndHttpStatusCode(JSONObject outputJson, Exception e) {
		if (outputJson.length() == 0) {
			try {
				outputJson.put(Constants.E_MESSAGE, e.getMessage());
			} catch (Exception ex) {
				ex.printStackTrace();
			}
			return new ResponseEntity<String>(outputJson.toString(), HttpStatus.INTERNAL_SERVER_ERROR);

		} else {
			return new ResponseEntity<String>(outputJson.toString(), HttpStatus.BAD_REQUEST);
		}
	}

	public static boolean validateEmailFormat(String email) {
		String emailPattern = "^[_A-Za-z0-9-\\+]+(\\.[_A-Za-z0-9-]+)*@"
				+ "[A-Za-z0-9-]+(\\.[A-Za-z0-9]+)*(\\.[A-Za-z]{2,})$";

		Pattern pattern = Pattern.compile(emailPattern);
		Matcher matcher = pattern.matcher(email);
		return matcher.matches();
	}

	public static boolean validateMobileNumber(String mobile) {
		if (StringUtils.isEmpty(mobile)) {
			return false;
		}
		if (mobile.length() != 10) {
			return false;
		}
		if (mobile.matches("[0-9]+")) {
			return true;
		} else {
			return false;
		}
	}

	public static String uuidGenerator(String name) {
		return String.valueOf(UUID.fromString(name));
	}

	public static void setPageDetails(int pageNo, int noOfRecords, long totalRecords, int totalNoOfPages,
			JSONObject pageDetails) throws JSONException {
		pageDetails.put(Constants.PAGE_NO, pageNo);
		pageDetails.put(Constants.NO_OF_RECORDS, noOfRecords);
		pageDetails.put(Constants.TOTAL_PAGES, totalNoOfPages);
		pageDetails.put(Constants.TOTAL_RECORDS, totalRecords);
	}

	public static ResourceBundle getResourceBundle(String resourceFileName) {
		return ResourceBundle.getBundle(resourceFileName, Locale.US);
	}

	public static String getStringFromJsonArray(JSONArray jsonArray) throws Exception {
		String lst = "";

		boolean ammendCommas = false;
		if (jsonArray != null && jsonArray.length() > 0) {

			for (int indexCount = 0; indexCount < jsonArray.length(); indexCount++) {
				if (ammendCommas) {
					lst = lst + ",";
				}
				lst = lst + "'" + jsonArray.getString(indexCount) + "'";
				ammendCommas = true;
			}
		}
		return lst;
	}

	public static String getStringFromList(List<String> list) throws Exception {
		String lst = "";

		boolean ammendCommas = false;
		if (list != null && list.size() > 0) {

			for (int indexCount = 0; indexCount < list.size(); indexCount++) {
				if (ammendCommas) {
					lst = lst + ",";
				}
				lst = lst + "'" + list.get(indexCount) + "'";
				ammendCommas = true;
			}
		}
		return lst;
	}

	public static List<String> getStringListFromJsonArray(JSONArray jsonArray) throws Exception {
		List<String> lst = null;
		if (jsonArray != null && jsonArray.length() > 0) {
			lst = new ArrayList<>();
			for (int indexCount = 0; indexCount < jsonArray.length(); indexCount++) {
				lst.add(jsonArray.getString(indexCount));
			}
		}
		return lst;
	}

	public static List<SkillSetDO> getSkillList(UserDO userDO, JobDO jobDO, JSONArray skillSetArray)
			throws JSONException {
		List<SkillSetDO> skillSetDOs = new ArrayList<SkillSetDO>();
		if (skillSetArray != null && skillSetArray.length() > 0) {
			for (int indexCount = 0; indexCount < skillSetArray.length(); indexCount++) {
				JSONObject skillObject = skillSetArray.getJSONObject(indexCount);
				SkillSetDO skillDO = new SkillSetDO();
				skillDO.setSkillRefrenceId(skillObject.optLong(Constants.SKILL_REFERENCE_ID));
				skillDO.setSkillId(skillObject.optLong(Constants.SKILL_ID));
				skillDO.setSkill(skillObject.optString(Constants.SKILL));
				if (userDO != null) {
					skillDO.setUserDO(userDO);
				} else if (jobDO != null) {
					skillDO.setJobDO(jobDO);
				}
				skillSetDOs.add(skillDO);
			}
		}
		return skillSetDOs;
	}

	public static List<AchievementDO> getAchievementDO(UserDO userDO, JSONArray achievementArray) throws JSONException {
		List<AchievementDO> achievementDOs = new ArrayList<AchievementDO>();
		if (achievementArray != null && achievementArray.length() > 0) {
			for (int indexCount = 0; indexCount < achievementArray.length(); indexCount++) {
				JSONObject achievementObject = achievementArray.getJSONObject(indexCount);
				AchievementDO skillDO = new AchievementDO();
				skillDO.setAchievementId(achievementObject.optLong(Constants.ACHIEVEMENT_ID));
				skillDO.setAchievement(achievementObject.optString(Constants.ACHIEVEMENT));
				skillDO.setUserDO(userDO);
				achievementDOs.add(skillDO);
			}
		}
		return achievementDOs;
	}

	public static JSONArray createSkillJson(List<SkillSetDO> skillSetDOs) throws JSONException {
		JSONArray skillArray = new JSONArray();
		for (SkillSetDO skillSetDO : skillSetDOs) {
			JSONObject skillObject = new JSONObject();
			skillObject.put(Constants.SKILL_REFERENCE_ID, skillSetDO.getSkillRefrenceId());
			skillObject.put(Constants.SKILL_ID, skillSetDO.getSkillId());
			skillObject.put(Constants.SKILL, skillSetDO.getSkill());

			skillArray.put(skillObject);
		}
		return skillArray;
	}

	public static JSONArray getAcheivementArray(List<AchievementDO> achievementDOs) throws JSONException {
		JSONArray achievementArray = new JSONArray();

		for (AchievementDO achievementDO : achievementDOs) {
			JSONObject achievementObject = new JSONObject();

			achievementObject.put(Constants.ACHIEVEMENT_ID, achievementDO.getAchievementId());
			achievementObject.put(Constants.ACHIEVEMENT, achievementDO.getAchievement());

			achievementArray.put(achievementObject);
		}
		return achievementArray;
	}

	public static JSONArray createEductionalDetailsJson(List<EducationDetailDO> educationaList) throws JSONException {
		JSONArray jsonArray = new JSONArray();
		if (educationaList != null) {
			for (EducationDetailDO educationDetails : educationaList) {
				JSONObject outputJson = new JSONObject();
				outputJson.put(Constants.EDUCATION_ID, educationDetails.getEducationId());
				outputJson.put(Constants.EDUCATION_TYPE, educationDetails.getEducationType());
				outputJson.put(Constants.SCHOOL_NAME, educationDetails.getSchoolName());
				outputJson.put(Constants.SESSION_START, educationDetails.getSessionStart());
				outputJson.put(Constants.SESSION_END, educationDetails.getSessionEnd());
				outputJson.put(Constants.SCORED_MARKS, educationDetails.getScoredMarks());
				outputJson.put(Constants.TOTAL_MARKS, educationDetails.getTotalMarks());
				outputJson.put(Constants.BOARD_NAME, educationDetails.getBoardName());
				outputJson.put(Constants.LOCATION, educationDetails.getLocation());
				outputJson.put(Constants.EDUCATION_TYPE_STREAM, educationDetails.getEducationTypeStream());
				jsonArray.put(outputJson);
			}
		}
		return jsonArray;
	}

	public static JSONArray getProfessionalDetailsJson(List<ProfessionalDO> professionalDOs) throws JSONException {
		JSONArray jsonArray = new JSONArray();
		if (professionalDOs != null) {
			for (ProfessionalDO professionalDO : professionalDOs) {
				JSONObject dataObject = new JSONObject();
				dataObject.put(Constants.PROFESSIONAL_ID, professionalDO.getProfessionalId());
				dataObject.put(Constants.COMPANY_NAME, professionalDO.getCompanyName());
				dataObject.put(Constants.JOINING_TYPE, professionalDO.getJoiningType());
				dataObject.put(Constants.DESIGNATION, professionalDO.getDesignation());
				dataObject.put(Constants.LOCATION, professionalDO.getLocation());
				dataObject.put(Constants.JOINED_FROM, professionalDO.getJoinedFrom());
				dataObject.put(Constants.WORKED_TILL, professionalDO.getToDate());
				dataObject.put(Constants.DESCRIPTION, professionalDO.getDescription());

				JSONArray projectDetailsArray = new JSONArray();
				if (professionalDO.getProjectDOs() != null) {
					for (ProjectDO projectDO : professionalDO.getProjectDOs()) {
						JSONObject projectObject = new JSONObject();
						projectObject.put(Constants.PROJECT_ID, projectDO.getProjectId());
						projectObject.put(Constants.PROJECT_NAME, projectDO.getProjectName());
						projectObject.put(Constants.TECH_USED, projectDO.getTechUsed());
						projectObject.put(Constants.DESCRIPTION, projectDO.getDiscription());
						projectObject.put(Constants.PROJECT_PROD_URL, projectDO.getProjectProdUrl());
						projectObject.put(Constants.ROLE_PLAYED, projectDO.getRolePlayed());
						projectObject.put(Constants.STARTED_FROM, projectDO.getFromDate());
						projectObject.put(Constants.END_ON, projectDO.getToDate());
						projectDetailsArray.put(projectObject);
					}
				}
				dataObject.put(Constants.PROJECT_DETAIL, projectDetailsArray);
				jsonArray.put(dataObject);
			}
		}
		return jsonArray;
	}

	public static List<EducationDetailDO> getEducationalDOs(UserDO userDO, JSONArray educationJsonArray) {
		List<EducationDetailDO> educationDetailsList = new ArrayList<>();
		if (educationJsonArray != null && educationJsonArray.length() > 0) {
			for (int jsonIndex = 0; jsonIndex < educationJsonArray.length(); jsonIndex++) {
				JSONObject educationObject = educationJsonArray.optJSONObject(jsonIndex);
				if (educationObject != null) {
					EducationDetailDO educationDetails = new EducationDetailDO();
					educationDetails.setEducationId(educationObject.optLong(Constants.EDUCATION_ID));
					educationDetails.setEducationType(educationObject.optString(Constants.EDUCATION_TYPE));
					educationDetails.setSchoolName(educationObject.optString(Constants.SCHOOL_NAME));
					educationDetails.setSessionStart(educationObject.optLong(Constants.SESSION_START));
					educationDetails.setSessionEnd(educationObject.optLong(Constants.SESSION_END));
					educationDetails.setScoredMarks(educationObject.optString(Constants.SCORED_MARKS));
					educationDetails.setTotalMarks(educationObject.optString(Constants.TOTAL_MARKS));
					educationDetails.setBoardName(educationObject.optString(Constants.BOARD_NAME));
					educationDetails.setLocation(educationObject.optString(Constants.LOCATION));
					educationDetails.setEducationTypeStream(Constants.EDUCATION_TYPE_STREAM);
					educationDetails.setUserDO(userDO);
					educationDetailsList.add(educationDetails);
				}
			}
		}
		return educationDetailsList;
	}

	public static List<ProfessionalDO> getProfessionalDO(UserDO userDO, JSONArray professionalArray) {
		List<ProfessionalDO> professionalDOs = new ArrayList<>();
		if (professionalArray != null && professionalArray.length() > 0) {
			for (int jsonIndex = 0; jsonIndex < professionalArray.length(); jsonIndex++) {
				JSONObject professionObject = professionalArray.optJSONObject(jsonIndex);
				if (professionObject != null) {
					ProfessionalDO professionalDO = new ProfessionalDO();
					professionalDO.setProfessionalId(professionObject.optLong(Constants.PROFESSIONAL_ID));
					professionalDO.setCompanyName(professionObject.optString(Constants.COMPANY_NAME));
					professionalDO.setDesignation(professionObject.optString(Constants.DESIGNATION));
					professionalDO.setLocation(professionObject.optString(Constants.LOCATION));
					professionalDO.setJoiningType(professionObject.optString(Constants.JOINING_TYPE));
					professionalDO.setJoinedFrom(professionObject.optLong(Constants.JOINED_FROM));
					professionalDO.setToDate(professionObject.optLong(Constants.WORKED_TILL));
					professionalDO.setDescription(professionObject.optString(Constants.DESCRIPTION));
					professionalDO.setUserDO(userDO);
					professionalDOs.add(professionalDO);
				}
			}
		}
		return professionalDOs;
	}

	public static JSONArray getJobTypeJson(List<JobTypeDO> jobTypeDOs) throws JSONException {
		JSONArray jobTypeArray = new JSONArray();
		for (JobTypeDO jobTypeDO : jobTypeDOs) {
			JSONObject jobTypeObject = new JSONObject();
			jobTypeObject.put(Constants.JOB_TYPE_ID, jobTypeDO.getJobTypeId());
			jobTypeObject.put(Constants.JOB_TYPE, jobTypeDO.getJobType());
			jobTypeArray.put(jobTypeObject);
		}
		return jobTypeArray;
	}

	public static List<JobTypeDO> getJobTypeList(JobDO jobDO, JSONArray jobTypeArray)
			throws JSONException {

		List<JobTypeDO> jobTypeDOs = new ArrayList<JobTypeDO>();
		if (jobTypeArray != null && jobTypeArray.length() > 0) {
			for (int indexCount = 0; indexCount < jobTypeArray.length(); indexCount++) {
				JSONObject jobTypeObject = jobTypeArray.optJSONObject(indexCount);
				String jobTypeString = jobTypeObject.optString(Constants.JOB_TYPE);
				JobTypeDO jobTypeDO = new JobTypeDO();
				jobTypeDO.setJobTypeId(jobTypeObject.optLong(Constants.JOB_TYPE_ID));
				jobTypeDO.setJobDO(jobDO);
				jobTypeDO.setJobType(jobTypeString);
				jobTypeDOs.add(jobTypeDO);
			}
		}
		return jobTypeDOs;
	}

	public static long getLongFromBigInt(Object object) {

		long id = 0;
		if (object != null) {
			BigInteger bi = (BigInteger) object;
			id = bi.longValue();
		}
		return id;
	}

	public static Long getCurrentLongTime() {
		Long curentTime = new Date().getTime();

		return curentTime;
	}

	public static String getDateOrTimeInFormatOf(Date date, String formatOf) {

		String covetedDate = "";
		try {
			SimpleDateFormat formatter = new SimpleDateFormat(formatOf);
			covetedDate = formatter.format(date);
		} catch (Exception ex) {
			ex.printStackTrace();
		}

		return covetedDate;
	}

	public static int generateOTP() {
		Random random = new Random();
		int otp = 100000 + random.nextInt(99999);
		return otp;
	}
}
