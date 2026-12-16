package com.assetloan.common;

/**
 * Membersihkan input user sebelum ditulis ke log (mencegah log injection / log forging).
 */
public final class LogSanitizer {

    private static final int MAX_LENGTH = 64;

    private LogSanitizer() {
    }

    public static String clean(String value) {
        if (value == null) {
            return "null";
        }
        String sanitized = value.replaceAll("[\\p{Cntrl}]", "_");
        return sanitized.length() > MAX_LENGTH ? sanitized.substring(0, MAX_LENGTH) + "..." : sanitized;
    }
}
