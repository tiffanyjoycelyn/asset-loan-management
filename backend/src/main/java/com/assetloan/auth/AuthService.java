package com.assetloan.auth;

import com.assetloan.auth.dto.UserResponse;
import com.assetloan.common.LogSanitizer;
import com.assetloan.common.TooManyRequestsException;
import com.assetloan.security.AppUserDetails;
import com.assetloan.security.LoginAttemptService;
import com.assetloan.security.TokenService;
import com.assetloan.user.User;
import com.assetloan.user.UserRepository;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String GENERIC_LOGIN_ERROR = "Username atau password salah.";

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;
    private final JwtDecoder jwtDecoder;

    public AuthService(AuthenticationManager authenticationManager,
                       UserRepository userRepository,
                       TokenService tokenService,
                       LoginAttemptService loginAttemptService,
                       JwtDecoder jwtDecoder) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.loginAttemptService = loginAttemptService;
        this.jwtDecoder = jwtDecoder;
    }

    public LoginResult login(String rawUsername, String password, String clientIp) {
        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        String attemptKey = clientIp + "|" + username;

        loginAttemptService.lockRemaining(attemptKey).ifPresent(remaining -> {
            throw new TooManyRequestsException(lockedMessage(remaining), remaining);
        });

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        } catch (BadCredentialsException | AccountStatusException ex) {
            loginAttemptService.recordFailure(attemptKey);
            log.warn("Login gagal: username='{}' ip={}", LogSanitizer.clean(username), LogSanitizer.clean(clientIp));
            // Pesan sama untuk username tidak ada / password salah / akun nonaktif
            throw new BadCredentialsException(GENERIC_LOGIN_ERROR);
        }

        loginAttemptService.recordSuccess(attemptKey);
        AppUserDetails principal = (AppUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new BadCredentialsException(GENERIC_LOGIN_ERROR));
        log.info("Login berhasil: userId={} role={}", user.getId(), user.getRole());
        return new LoginResult(UserResponse.from(user), tokenService.issue(user));
    }

    /**
     * Mencabut token di server (bukan sekadar menghapus cookie): versi token user dinaikkan
     * sehingga token yang mungkin sudah tersalin tidak bisa dipakai lagi.
     */
    @Transactional
    public void logout(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return;
        }
        try {
            Jwt jwt = jwtDecoder.decode(tokenValue);
            Long userId = Long.valueOf(jwt.getSubject());
            userRepository.incrementTokenVersion(userId);
            log.info("Logout: token dicabut untuk userId={}", userId);
        } catch (JwtException | NumberFormatException ex) {
            // Token sudah tidak valid / kedaluwarsa: tidak ada yang perlu dicabut
            log.debug("Logout dengan token yang sudah tidak valid");
        }
    }

    private static String lockedMessage(Duration remaining) {
        long minutes = Math.max(1, (remaining.toSeconds() + 59) / 60);
        return "Terlalu banyak percobaan login yang gagal. Silakan coba lagi dalam " + minutes + " menit.";
    }
}
