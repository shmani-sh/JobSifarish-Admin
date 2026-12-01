package com.jobSifarish.util;

import java.util.Locale;
import java.util.ResourceBundle;

/** Small shared helpers. (The JSON-building helpers of the old raw-String endpoints were removed with them.) */
public final class CommonUtils {

	private CommonUtils() {
	}

	public static Long getCurrentLongTime() {
		return System.currentTimeMillis();
	}

	public static ResourceBundle getResourceBundle(String resourceFileName) {
		return ResourceBundle.getBundle(resourceFileName, Locale.US);
	}
}
