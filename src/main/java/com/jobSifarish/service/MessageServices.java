package com.jobSifarish.service;

import org.springframework.http.ResponseEntity;

public interface MessageServices {

    ResponseEntity<String> getMessageList(String requestBody);
}