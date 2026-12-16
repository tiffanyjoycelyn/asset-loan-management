package com.assetloan.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 401 dalam format JSON (tanpa redirect / halaman login HTML). Cookie token yang sudah
 * tidak valid sekalian dihapus dari browser.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ApiErrorWriter errorWriter;
    private final AuthCookieService authCookieService;

    public RestAuthenticationEntryPoint(ApiErrorWriter errorWriter, AuthCookieService authCookieService) {
        this.errorWriter = errorWriter;
        this.authCookieService = authCookieService;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (authCookieService.readAccessToken(request).isPresent()) {
            response.addHeader(HttpHeaders.SET_COOKIE, authCookieService.clearAccessTokenCookie().toString());
        }
        errorWriter.write(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Silakan login terlebih dahulu atau sesi Anda telah berakhir.", request.getRequestURI());
    }
}
