package com.assetloan.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Validasi yang butuh konteks (misal tanggal hari ini), dilaporkan per field
 * dengan format yang sama seperti Bean Validation.
 */
public class RequestValidationException extends ApiException {

    private final Map<String, String> fieldErrors;

    public RequestValidationException(Map<String, String> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Data yang dikirim tidak valid.");
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public static RequestValidationException of(String field, String message) {
        return new RequestValidationException(Map.of(field, message));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
