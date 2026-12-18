package com.jobSifarish.analytics.dto;

/** One chart point with a count. */
public record CountBucketDTO(String label, String from, String to, long count) {
}
