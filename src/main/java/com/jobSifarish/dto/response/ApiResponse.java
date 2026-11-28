package com.jobSifarish.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private Integer code;
    private String status;
    private String message;
    private T data;
    private PageMetadata page;
    private Object meta;

    public ApiResponse() {
    }

    public ApiResponse(int code, String message, T data) {
        this.code = code;
        this.status = (code >= 200 && code < 300) ? "SUCCESS" : "ERROR";
        this.message = message;
        this.data = data;
    }

    public ApiResponse(int code, String message, T data, PageMetadata page) {
        this(code, message, data);
        this.page = page;
    }

    public ApiResponse(int code, String message, T data, PageMetadata page, Object meta) {
        this(code, message, data, page);
        this.meta = meta;
    }

    public ApiResponse(int code, String message) {
        this(code, message, null);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    public static <T> ApiResponse<T> success(int code, String message, T data) {
        return new ApiResponse<>(code, message, data);
    }

    public static <T> ApiResponse<T> success(String message, T data, PageMetadata page) {
        return new ApiResponse<>(200, message, data, page);
    }

    public static <T> ApiResponse<T> success(int code, String message, T data, PageMetadata page) {
        return new ApiResponse<>(code, message, data, page);
    }

    public static <T> ApiResponse<T> success(int code, String message, T data, PageMetadata page, Object meta) {
        return new ApiResponse<>(code, message, data, page, meta);
    }

    public static <T> ApiResponse<T> messageOnly(String message) {
        return new ApiResponse<>(200, message);
    }

    public static <T> ApiResponse<T> messageOnly(int code, String message) {
        return new ApiResponse<>(code, message);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        ApiResponse<T> response = new ApiResponse<>();
        response.setCode(code);
        response.setStatus("ERROR");
        response.setMessage(message);
        return response;
    }

    public static <T> ApiResponse<T> error(String statusStr, String message) {
        int statusCode = 500;
        try {
            statusCode = Integer.parseInt(statusStr);
        } catch (Exception ignored) {
            statusCode = switch (statusStr.toUpperCase()) {
                case "BAD_REQUEST" -> 400;
                case "UNAUTHORIZED" -> 401;
                case "FORBIDDEN", "ACCOUNT_BLOCKED", "ACCOUNT_NOT_VERIFIED" -> 403;
                case "NOT_FOUND", "USER_NOT_FOUND" -> 404;
                case "CONFLICT" -> 409;
                case "TOO_MANY_REQUESTS", "RATE_LIMIT_EXCEEDED" -> 429;
                default -> 500;
            };
        }
        return error(statusCode, message);
    }
}
