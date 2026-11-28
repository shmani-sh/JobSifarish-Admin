package com.jobSifarish.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

public interface FileUploadService {

    ResponseEntity<String> uploadProfilePicture(String requestBody, HttpServletRequest request) throws Exception;

    ResponseEntity<String> uploadCoverImageImage(String requestBody, HttpServletRequest request) throws Exception;
}