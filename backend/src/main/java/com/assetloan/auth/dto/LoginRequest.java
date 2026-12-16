package com.assetloan.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Username wajib diisi")
        @Size(max = 50, message = "Username maksimal 50 karakter")
        String username,

        @NotBlank(message = "Password wajib diisi")
        @Size(max = 128, message = "Password maksimal 128 karakter")
        String password) {

    @Override
    public String toString() {
        // jangan pernah mencetak password ke log
        return "LoginRequest[username=" + username + ", password=***]";
    }
}
