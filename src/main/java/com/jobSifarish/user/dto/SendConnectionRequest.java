package com.jobSifarish.user.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendConnectionRequest {

    @Size(max = 300, message = "Connection note cannot exceed 300 characters")
    private String connectionNote;
}
