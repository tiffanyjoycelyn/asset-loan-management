package com.assetloan.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

/**
 * 403 dalam format JSON. Kegagalan CSRF diberi kode khusus agar frontend bisa
 * mengambil token baru lalu mengulang request sekali.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ApiErrorWriter errorWriter;

    public RestAccessDeniedHandler(ApiErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        if (accessDeniedException instanceof CsrfException) {
            errorWriter.write(response, HttpStatus.FORBIDDEN, "CSRF_INVALID",
                    "Token keamanan (CSRF) tidak valid atau kedaluwarsa. Muat ulang halaman lalu coba lagi.",
                    request.getRequestURI());
            return;
        }
        errorWriter.write(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Anda tidak memiliki akses ke fitur ini.", request.getRequestURI());
    }
}
