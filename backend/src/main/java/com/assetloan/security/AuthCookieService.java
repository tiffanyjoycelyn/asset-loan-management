package com.assetloan.security;

import com.assetloan.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Token akses disimpan di cookie HttpOnly sehingga tidak bisa dibaca JavaScript (aman dari
 * pencurian lewat XSS), SameSite=Strict (tidak ikut terkirim dari situs lain) dan hanya
 * dikirim ke path /api.
 */
@Component
public class AuthCookieService {

    private static final String COOKIE_PATH = "/api";

    private final String cookieName;
    private final boolean secure;

    public AuthCookieService(AppProperties properties) {
        this.cookieName = properties.security().cookie().name();
        this.secure = properties.security().cookie().secure();
    }

    public ResponseCookie accessTokenCookie(IssuedToken token) {
        return baseCookie(token.value()).maxAge(token.ttl()).build();
    }

    public ResponseCookie clearAccessTokenCookie() {
        return baseCookie("").maxAge(Duration.ZERO).build();
    }

    public Optional<String> readAccessToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
        return ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(COOKIE_PATH);
    }
}
