package com.jobSifarish.admin.controller;

import com.jobSifarish.admin.service.AdminMessageServices;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/messages")
@CrossOrigin
@RequiredArgsConstructor
@Tag(name = "Admin - Messages", description = "Admin operations for viewing platform message logs and audit trails")
public class AdminMessageController {

    private final AdminMessageServices messageServices;

    @Operation(summary = "Get Admin Message Audit List", description = "Fetches messages between users or by conversation ID, including soft-deleted messages")
    @PostMapping("/list")
    public ResponseEntity<String> getMessageList(@RequestBody String requestBody) throws Exception {
        return messageServices.getMessageList(requestBody);
    }
}
