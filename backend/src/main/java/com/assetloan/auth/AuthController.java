package com.assetloan.auth;

import com.assetloan.auth.dto.LoginRequest;
import com.assetloan.auth.dto.UserResponse;
import com.assetloan.security.AuthCookieService;
import com.assetloan.security.AuthUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;
    private final CookieCsrfTokenRepository csrfTokenRepository;

    public AuthController(AuthService authService,
                          AuthCookieService authCookieService,
                          CookieCsrfTokenRepository csrfTokenRepository) {
        this.authService = authService;
        this.authCookieService = authCookieService;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    /** Memastikan browser memiliki cookie XSRF-TOKEN sebelum request POST/PUT/DELETE pertama. */
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken(); // memicu pembuatan cookie bila belum ada
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest body,
                                              HttpServletRequest request,
                                              HttpServletResponse response) {
        LoginResult result = authService.login(body.username(), body.password(), request.getRemoteAddr());
        response.addHeader(HttpHeaders.SET_COOKIE, authCookieService.accessTokenCookie(result.token()).toString());
        rotateCsrfToken(request, response);
        return ResponseEntity.ok(result.user());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(authCookieService.readAccessToken(request).orElse(null));
        response.addHeader(HttpHeaders.SET_COOKIE, authCookieService.clearAccessTokenCookie().toString());
        rotateCsrfToken(request, response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser user) {
        return UserResponse.from(user);
    }

    /** Token CSRF baru setiap kali status login berubah (mencegah CSRF token fixation). */
    private void rotateCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken freshToken = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(freshToken, request, response);
    }
}
