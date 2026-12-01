package com.jobSifarish.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * The one response envelope of the admin API: {@code code}, {@code status}, {@code message}, a typed
 * {@code data} DTO and, for lists, a {@code page} block. Built only through the static factories, so every
 * endpoint returns the same shape and no endpoint assembles JSON by hand.
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private static final String SUCCESS = "SUCCESS";
    private static final String ERROR = "ERROR";

    private final Integer code;
    private final String status;
    private final String message;
    private final T data;
    private final PageMetadata page;

    private ApiResponse(int code, String status, String message, T data, PageMetadata page) {
        this.code = code;
        this.status = status;
        this.message = message;
        this.data = data;
        this.page = page;
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return success(200, message, data);
    }

    public static <T> ApiResponse<T> success(int code, String message, T data) {
        return new ApiResponse<>(code, SUCCESS, message, data, null);
    }

    /** A page of DTOs: {@code data} holds the items, {@code page} the paging block. */
    public static <T> ApiResponse<List<T>> page(String message, Page<T> page) {
        return new ApiResponse<>(200, SUCCESS, message, page.getContent(), PageMetadata.from(page));
    }

    public static <T> ApiResponse<T> messageOnly(String message) {
        return new ApiResponse<>(200, SUCCESS, message, null, null);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, ERROR, message, null, null);
    }
}
