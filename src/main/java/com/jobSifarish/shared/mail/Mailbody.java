package com.jobSifarish.shared.mail;

import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.user.entity.UserDO;

public class Mailbody {

	public static String generateOtpMail(String fullName, int otp) {

		String otpMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'>"
				+ "<h2 style='color: #333;'>Dear " + fullName + ",</h2>"
				+ "<p style='color: #333;'>Thank you for choosing JobSifarish. We're excited to have you with us! "
				+ "To complete your registration and verify your email address, please use the following One-Time Password (OTP):</p>"
				+ "<p style='color: #333;'><strong>" + otp + "</strong></p>"
				+ "<p style='color: #333;'>This code is valid for 10 minutes. Please do not share this OTP with anyone.</p>"
				+ "<p style='color: #333;'>Should you encounter any issues or have any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333;'>Thank you for verifying your email. Welcome to JobSifarish!</p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p>  </div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></body>";

		return otpMail;
	}

	public static String forgotPasswordMailBody(String fullName, int otp) {
		String otpMail = "<div style='font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0;'> "
				+ "<div style='max-width: 600px; margin: 20px auto; background: #ffffff; padding: 20px; box-shadow: 0 0 10px rgba(0, 0, 0, 0.1);'> "
				+ "<div style='background-color: #F1BB46; color: white; padding: 10px 20px; text-align: center;'> "
				+ "<h1>Jobsifarish Account Recovery</h1></div><div style='padding: 20px; text-align: left;'> <p>Dear "
				+ fullName + ",</p> "
				+ "<p>You recently requested to reset your password for your Jobsifarish account. To ensure your account security, "
				+ "please use the following One-Time Password (OTP) to proceed with resetting your password:</p> "
				+ "<p><strong>OTP: " + otp + "</strong></p> "
				+ "<p>This OTP is valid for 10 minutes and is intended for use only in your current password reset process.</p> "
				+ "<p>If you did not request a password reset, please ignore this email or contact us immediately if you believe this was a mistake.</p> "
				+ "<p>Thank you for using Jobsifarish.</p> </div> "
				+ "<div style='background-color: #dddddd; padding: 10px 20px; text-align: center; font-size: 12px;'> "
				+ "Best regards,<br> The Jobsifarish Team<br>  <a href='https://jobsifarish.com' target='_blank' "
				+ "style='color: #0000EE;'>Visit Our Website</a> </div> </div> </div>";
		return otpMail;
	}

	public static String passwordChangeMailBody(String fullName) {
		String otpMail = "<div style='font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0;'> "
				+ "<div style='max-width: 600px; margin: 20px auto; background: #ffffff; padding: 20px; "
				+ "box-shadow: 0 0 10px rgba(0, 0, 0, 0.1);'> "
				+ "<div style='background-color: #F1BB46; color: white; padding: 10px 20px; text-align: center;'> "
				+ "<h1>Password Changed Successfully</h1> </div> <div style='padding: 20px; text-align: left;'> "
				+ "<p>Dear " + fullName + ",</p> <p>We're confirming that your password has been successfully changed. "
				+ "If you did not initiate this change, please contact our support team immediately to secure your account.</p> "
				+ "<p>Your account security is our top priority. If you have any questions or need further assistance, please do not hesitate to contact us.</p> "
				+ "<p>Thank you for using Jobsifarish.</p> </div> "
				+ "<div style='background-color: #dddddd; padding: 10px 20px; text-align: center; font-size: 12px;'> Best regards,"
				+ "<br> The Jobsifarish Team <br> "
				+ "<a href='https://jobsifarish.com' target='_blank' style='color: #0000EE;'>Visit Our Website</a> "
				+ "</div> </div> </div>";

		return otpMail;
	}

	public static String changePasswordMailBody(String fullName, int otp) {
		String otpMail = "<div style='font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0;'> "
				+ "<div style='max-width: 600px; margin: 20px auto; background: #ffffff; padding: 20px; box-shadow: 0 0 10px rgba(0, 0, 0, 0.1);'> "
				+ "<div style='background-color: #F1BB46; color: white; padding: 10px 20px; text-align: center;'> "
				+ "<h1>Change Password</h1></div><div style='padding: 20px; text-align: left;'> <p>Dear " + fullName
				+ ",</p> "
				+ "<p>You recently requested to change your password for your Jobsifarish account. To ensure your account security, "
				+ "please use the following One-Time Password (OTP) to proceed with changing your password:</p> "
				+ "<p><strong>OTP: " + otp + "</strong></p> "
				+ "<p>This OTP is valid for 10 minutes and is intended for use only in your current password change process.</p> "
				+ "<p>If you did not request a password change, please ignore this email or contact us immediately if you believe this was a mistake.</p> "
				+ "<p>Thank you for using Jobsifarish.</p> </div> "
				+ "<div style='background-color: #dddddd; padding: 10px 20px; text-align: center; font-size: 12px;'> "
				+ "Best regards,<br> The Jobsifarish Team<br>  <a href='https://jobsifarish.com' target='_blank' "
				+ "style='color: #0000EE;'>Visit Our Website</a> </div> </div> </div>";
		return otpMail;
	}

	public static String getConnectionRequestMailBody(String senderName, String recieverName) {
		String requestMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'>"
				+ "<h2 style='color: #333;'>Dear " + recieverName + ",</h2>" + "<p style='color: #333;'><strong>"
				+ senderName + "</strong> would like to connect with you to explore potential "
				+ "collaboration opportunities and share insights relevant to your field</p>"
				+ "<p style='color: #333;'>Should you encounter any issues or have any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p>  </div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></div>";

		return requestMail;
	}

	public static String getConnectionApprovalMailBody(String senderName) {
		String requestMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; "
				+ "background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; "
				+ "box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'>" + "<p><strong>" + senderName
				+ "</strong> is pleased to accept the connection. "
				+ "We look forward to exploring potential collaboration opportunities "
				+ "and sharing insights relevant to our mutual interests.</p>"
				+ "<p>Please feel free to reach out at your convenience to set up a meeting or call to discuss further.</p>"
				+ "<p style='color: #333;'>Should you encounter any issues or have any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p>  </div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></div>";

		return requestMail;
	}

	public static String getJobApplyMailBody(UserDO userDO) {
		String requestMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; "
				+ "background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; "
				+ "box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'><h1 style='color: #333333;'>New Job Application</h1>"
				+ "<p style='color: #666666; line-height: 1.6;'>Hello,</p>"
				+ "<p style='color: #666666; line-height: 1.6;'>We're writing to inform you that a "
				+ "new candidate has applied for the position you posted on our job portal. Here are the details:</p>"
				+ "<ul>" + "\t<li><strong>Name : </strong> " + userDO.getFullName() + "</li>";

		if (userDO != null && userDO.getProfessionalDOs() != null && userDO.getProfessionalDOs().size() > 0) {
			ProfessionalDO professionalDO = userDO.getProfessionalDOs().get(0);
			requestMail += "<li><strong>designation : </strong> " + professionalDO.getDesignation() + "</li>";
			requestMail += "<li><strong>Company : </strong> " + professionalDO.getCompanyName() + "</li></ul>";
		} else {
			requestMail += "<li><strong>designation : </strong> " + userDO.getJobProfileName() + "</li>" + "</ul>";
		}

		requestMail += "<p style='color: #666666; line-height: 1.6;'>You can review their application and "
				+ "contact them for further steps.</p>"
				+ "<p style='color: #666666; line-height: 1.6;'>Should you encounter any issues or have "
				+ "any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p></div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></div>";

		return requestMail;
	}

	public static String getPostJobMailBody(JobDO jobDO) {
		String requestMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; "
				+ "background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; "
				+ "box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'><h1 style='color: #333333;'>New Job Opportunity</h1>"
				+ "<p style='color: #666666; line-height: 1.6;'>Hello,</p>"
				+ "<p style='color: #666666; line-height: 1.6;'>We're excited to announce a new job opportunity at "
				+ jobDO.getCompanyName() + ". Here are the details:</p>" + "    <ul>"
				+ "<li><strong>Position:</strong> " + jobDO.getJobTitle() + " </li>" + "<li><strong>Location:</strong> "
				+ jobDO.getLocation() + " </li>" + "</ul>"
				+ "<p style='color: #666666; line-height: 1.6;'>If you're interested or know someone who might be a good fit, please apply through our job portal.</p>"
				+ "<p>Please feel free to reach out at your convenience to set up a meeting or call to discuss further.</p>"
				+ "<p style='color: #333;'>Should you encounter any issues or have any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p>  </div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></div>";

		return requestMail;
	}

	public static String getMeetingScheduleMailBody(String senderName, String recievedName, String meetingDate,
			String meetingTime) {
		String requestMail = "<div style='font-family: Roboto; margin: 0px; padding: 20px; "
				+ "background-color: #f4f4f4; color: #333;'>"
				+ "<div style='background-color: #fff; padding: 20px; border-radius: 5px; "
				+ "box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);'>"
				+ "<h1>Meeting Invitation: Career Exploration and Guidance</h1><p> Dear <strong>" + recievedName
				+ "</strong> <br> " + senderName
				+ " has scheduled a meeting with you to explore potential career paths and provide guidance. "
				+ "This meeting is an excellent opportunity to discuss your career objectives and to receive personalized "
				+ "advice tailored to your aspirations and skills. Please find the details of the meeting below: </p>"
				+ "<ul><li><strong>Date:</strong> " + meetingDate + " </li>" + "<li><strong>Time:</strong> "
				+ meetingTime + " </li>"

				+ "</ul>"
				+ "<p>Please feel free to reach out at your convenience to set up a meeting or call to discuss further.</p>"
				+ "<p style='color: #333;'>Should you encounter any issues or have any questions, please do not hesitate to "
				+ "contact our support team at <a href='mailto:service@jobsifarish.com' style='color: #0066cc; "
				+ "text-decoration: none;'>service@jobsifarish.com</a></p>"
				+ "<p style='color: #333; margin-bottom: 0.1em;'>Best Regards,</p>"
				+ "<p style='color: #333; margin-top: 0.1em;'>JobSifarish Team</p>  </div>"
				+ "<div style='margin-top: 20px; font-size: 0.9em; text-align: center; color: #666;'>"
				+ "&copy; JobSifarish. All rights reserved. </div></div>";

		return requestMail;
	}

	public static String generateNotificationMail(String senderfullName, String senderemailAddress,
			String reciverfullName, String reciveremailAddress, String message) {
		String mailBody = "";

		mailBody = "<div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;'><p>Dear "
				+ reciverfullName + ",</p><p>I hope this email finds you well.</p>"
				+ "<p>It is imperative that I bring to your immediate attention an urgent notification regarding "
				+ message + ". This notification requires your prompt action or awareness.</p>"
				+ "<p>Your prompt attention to this matter is greatly appreciated.</p>"
				+ "<p>Should you have any questions or need further assistance, please do not hesitate to "
				+ "contact us at <a href='mailto:service@jobsifarish.com' style='color: #0066cc;"
				+ "text-decoration: none;'>service@jobsifarish.com</a>.</p>"
				+ "<p>Thank you for your cooperation.</p><p>Best regards,</p><p>Job Sifarish Team</div>";

		return mailBody;
	}

	public static String generateNotificationMailForPaymentRecieve(String senderfullName, String reciverfullName,
			String topicName) {
		String mailBody = "";

		mailBody = "<div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;'><p>Dear "
				+ reciverfullName + ",</p><p>I hope this email finds you well.</p>"
				+ "<p>I am writing to inform you that " + senderfullName
				+ " has successfully completed the payment for the upcoming live session on " + topicName
				+ "<p>Your prompt attention to this matter is greatly appreciated.</p>"
				+ "<p>Should you have any questions or need further assistance, please do not hesitate to "
				+ "contact us at <a href='mailto:service@jobsifarish.com' style='color: #0066cc;"
				+ "text-decoration: none;'>service@jobsifarish.com</a>.</p>"
				+ "<p>Thank you for your cooperation.</p><p>Best regards,</p><p>Job Sifarish Team</div>";

		return mailBody;
	}
}
