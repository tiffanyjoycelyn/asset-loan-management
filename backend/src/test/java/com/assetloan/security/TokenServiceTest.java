package com.assetloan.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.assetloan.user.Role;
import com.assetloan.user.User;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class TokenServiceTest {

    private static final String ISSUER = "asset-loan-api";

    private final SecretKey key = key("test-secret-key-0123456789-abcdefghij");
    private final TokenService tokenService = new TokenService(
            new NimbusJwtEncoder(new ImmutableSecret<>(key)), ISSUER, Duration.ofMinutes(30), Clock.systemUTC());

    @Test
    void issuedTokenContainsOnlyUserIdAndVersion() {
        IssuedToken token = tokenService.issue(user(7L));

        Jwt jwt = decoder(key).decode(token.value());

        assertEquals("7", jwt.getSubject());
        assertEquals(ISSUER, jwt.getClaimAsString("iss"));
        Object version = jwt.getClaims().get(TokenService.TOKEN_VERSION_CLAIM);
        assertTrue(version instanceof Number);
        assertEquals(0, ((Number) version).intValue());
        assertTrue(jwt.getClaims().get("role") == null, "role tidak boleh dipercaya dari token");
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        IssuedToken token = tokenService.issue(user(7L));
        NimbusJwtDecoder otherDecoder = decoder(key("another-secret-key-9876543210-zyxwvut"));

        assertThrows(JwtException.class, () -> otherDecoder.decode(token.value()));
    }

    @Test
    void tamperedTokenIsRejected() {
        IssuedToken token = tokenService.issue(user(7L));
        String[] parts = token.value().split("\\.");
        String tampered = parts[0] + "." + parts[1] + "x." + parts[2];

        assertThrows(JwtException.class, () -> decoder(key).decode(tampered));
    }

    private static NimbusJwtDecoder decoder(SecretKey secretKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    private static SecretKey key(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    private static User user(Long id) {
        User user = new User("admin", "hash", "Administrator", Role.ADMIN, LocalDateTime.now());
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
