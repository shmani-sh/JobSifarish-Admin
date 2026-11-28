package com.jobSifarish.admin.service;

import org.springframework.http.ResponseEntity;

public interface AdminMessageServices {

    ResponseEntity<String> getMessageList(String requestBody);
}