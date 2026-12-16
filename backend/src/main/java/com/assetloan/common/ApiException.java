package com.assetloan.common;

import org.springframework.http.HttpStatus;

/**
 * Exception bisnis yang aman ditampilkan ke klien (pesannya memang ditujukan untuk user).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
