package com.assetloan.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

/**
 * Mengambil JWT dari cookie HttpOnly (bukan dari header Authorization / localStorage).
 *
 * <p>Endpoint publik seperti login diabaikan supaya cookie lama yang sudah kedaluwarsa
 * tidak membuat user gagal login kembali.
 */
public class CookieBearerTokenResolver implements BearerTokenResolver {

    private final AuthCookieService authCookieService;
    private final Set<String> ignoredPaths;

    public CookieBearerTokenResolver(AuthCookieService authCookieService, Set<String> ignoredPaths) {
        this.authCookieService = authCookieService;
        this.ignoredPaths = Set.copyOf(ignoredPaths);
    }

    @Override
    public String resolve(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (ignoredPaths.contains(path)) {
            return null;
        }
        return authCookieService.readAccessToken(request).orElse(null);
    }
}
