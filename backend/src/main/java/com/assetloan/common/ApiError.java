package com.assetloan.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Format error yang seragam untuk seluruh API. Tidak pernah memuat stack trace
 * atau detail internal.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        Map<String, String> fieldErrors,
        String path) {

    public static ApiError of(HttpStatus status, String code, String message, String path) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, null, path);
    }

    public ApiError withFieldErrors(Map<String, String> errors) {
        return new ApiError(timestamp, status, error, code, message, errors, path);
    }
}
