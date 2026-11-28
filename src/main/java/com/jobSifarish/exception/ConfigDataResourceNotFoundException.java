package com.jobSifarish.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.NOT_FOUND)
public class ConfigDataResourceNotFoundException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ConfigDataResourceNotFoundException(String message) {
		super(message);
	}
}