package com.assetloan.config;

import com.assetloan.security.AuthCookieService;
import com.assetloan.security.CookieBearerTokenResolver;
import com.assetloan.security.JwtUserAuthenticationConverter;
import com.assetloan.security.RestAccessDeniedHandler;
import com.assetloan.security.RestAuthenticationEntryPoint;
import com.assetloan.security.SpaCsrfTokenRequestHandler;
import com.assetloan.user.UserRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Set;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * Konfigurasi keamanan utama.
 *
 * <ul>
 *   <li>Stateless: tidak ada HTTP session; identitas dibawa JWT di cookie HttpOnly.</li>
 *   <li>CSRF aktif (cookie XSRF-TOKEN + header X-XSRF-TOKEN) karena autentikasi memakai cookie.</li>
 *   <li>Otorisasi berlapis: aturan URL di sini + {@code @PreAuthorize} di setiap controller.</li>
 *   <li>Default deny: endpoint yang tidak terdaftar otomatis ditolak.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final int MIN_SECRET_BYTES = 32;

    /** Endpoint publik: cookie token (mungkin sudah kedaluwarsa) diabaikan di sini. */
    private static final Set<String> TOKEN_IGNORED_PATHS = Set.of(
            "/api/auth/login", "/api/auth/logout", "/api/auth/csrf");

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtDecoder jwtDecoder,
                                                   UserRepository userRepository,
                                                   AuthCookieService authCookieService,
                                                   CookieCsrfTokenRepository csrfTokenRepository,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                // Frontend diakses lewat proxy (Vite / nginx) sehingga same-origin: CORS tidak dibuka sama sekali
                .cors(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/user/**").hasRole("USER")
                        .requestMatchers("/error").permitAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(new CookieBearerTokenResolver(authCookieService, TOKEN_IGNORED_PATHS))
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(new JwtUserAuthenticationConverter(userRepository)))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(AppProperties properties) {
        // HttpOnly=false memang disengaja: JavaScript milik SPA harus bisa membaca token ini
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        boolean secure = properties.security().cookie().secure();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Strict").secure(secure));
        return repository;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /** AuthenticationManager (DaoAuthenticationProvider + BCrypt) untuk endpoint login. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecretKey jwtSigningKey(AppProperties properties) {
        String secret = properties.security().jwt().secret();
        if (secret == null || secret.isBlank()) {
            log.warn("JWT_SECRET belum di-set. Memakai kunci acak sementara: semua sesi login akan hilang "
                    + "setiap kali aplikasi restart. Set JWT_SECRET di file .env untuk kunci yang tetap.");
            byte[] randomKey = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(randomKey);
            return new SecretKeySpec(randomKey, "HmacSHA256");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET terlalu pendek: minimal " + MIN_SECRET_BYTES
                    + " byte. Generate dengan: openssl rand -base64 48");
        }
        if (secret.startsWith("ganti-")) {
            log.warn("JWT_SECRET masih memakai nilai contoh dari .env.example. "
                    + "Ganti dengan hasil 'openssl rand -base64 48' sebelum dipakai di luar komputer lokal.");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey, AppProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // Validasi exp/nbf + issuer. Algoritma dikunci ke HS256 (mencegah serangan "alg: none" / alg confusion)
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.security().jwt().issuer()));
        return decoder;
    }
}
