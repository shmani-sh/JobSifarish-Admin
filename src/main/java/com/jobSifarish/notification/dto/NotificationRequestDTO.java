package com.jobSifarish.notification.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequestDTO {

    @JsonProperty("pageNo")
    @JsonAlias({"page", "page_no"})
    @Builder.Default
    private int pageNo = 1;

    @JsonProperty("noOfRecords")
    @JsonAlias({"pageSize", "size", "limit", "no_of_records"})
    @Builder.Default
    private int noOfRecords = 10;
}