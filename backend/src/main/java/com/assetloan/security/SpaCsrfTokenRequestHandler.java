package com.assetloan.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

/**
 * Proteksi CSRF untuk SPA (pola "double submit cookie" dari dokumentasi Spring Security):
 * server menaruh token di cookie XSRF-TOKEN, frontend mengirimnya kembali di header
 * X-XSRF-TOKEN. Situs lain tidak bisa membaca cookie tersebut sehingga tidak bisa memalsukan header.
 */
public final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
        // Proteksi BREACH untuk token yang dirender di response
        this.xor.handle(request, response, csrfToken);
        // Paksa token dimuat agar cookie XSRF-TOKEN selalu tersedia untuk frontend
        csrfToken.get();
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        String headerValue = request.getHeader(csrfToken.getHeaderName());
        // Header dari SPA berisi nilai mentah dari cookie -> gunakan handler biasa
        return (StringUtils.hasText(headerValue) ? this.plain : this.xor).resolveCsrfTokenValue(request, csrfToken);
    }
}
