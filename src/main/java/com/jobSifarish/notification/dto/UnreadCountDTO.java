package com.jobSifarish.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnreadCountDTO {

    @JsonProperty("notification")
    private int notification;

    @JsonProperty("message")
    private int message;

    @JsonProperty("total")
    private int total;

    public static UnreadCountDTO of(int notification, int message) {
        return UnreadCountDTO.builder()
                .notification(notification)
                .message(message)
                .total(notification + message)
                .build();
    }
}