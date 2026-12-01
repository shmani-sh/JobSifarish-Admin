package com.jobSifarish.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * A rule-violation the client can act on (bad input, wrong state, conflict, missing gateway...).
 * The message is always safe to show to the admin UI; it never carries stack/internal details.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, message);
    }

    public static BusinessException unavailable(String message) {
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public static BusinessException badGateway(String message) {
        return new BusinessException(HttpStatus.BAD_GATEWAY, message);
    }
}
