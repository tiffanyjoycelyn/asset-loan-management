package com.assetloan.common;

import org.springframework.http.HttpStatus;

/**
 * Permintaan valid secara format, tetapi melanggar aturan bisnis / state data saat ini.
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}
