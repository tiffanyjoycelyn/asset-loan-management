package com.assetloan.user;

public enum Role {
    ADMIN,
    USER;

    /** Nama authority yang dipakai Spring Security, misal {@code ROLE_ADMIN}. */
    public String authority() {
        return "ROLE_" + name();
    }
}
