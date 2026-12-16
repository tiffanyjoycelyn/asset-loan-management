package com.assetloan.security;

import com.assetloan.user.User;
import com.assetloan.user.UserRepository;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Setelah tanda tangan & masa berlaku JWT diverifikasi, token dicocokkan lagi dengan database:
 * <ul>
 *   <li>user harus masih ada dan aktif;</li>
 *   <li>versi token harus sama (logout menaikkan versi sehingga token lama langsung ditolak);</li>
 *   <li>role diambil dari database, jadi perubahan role berlaku seketika.</li>
 * </ul>
 * Sengaja bukan Spring bean agar tidak terdaftar sebagai converter MVC.
 */
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    public JwtUserAuthenticationConverter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = parseUserId(jwt.getSubject());
        Object versionClaim = jwt.getClaims().get(TokenService.TOKEN_VERSION_CLAIM);
        if (userId == null || !(versionClaim instanceof Number tokenVersion)) {
            throw new InvalidBearerTokenException("Token tidak valid");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidBearerTokenException("Token tidak valid"));
        if (!user.isEnabled() || user.getTokenVersion() != tokenVersion.intValue()) {
            throw new InvalidBearerTokenException("Sesi sudah tidak berlaku");
        }

        return UsernamePasswordAuthenticationToken.authenticated(
                AuthUser.from(user),
                null,
                List.of(new SimpleGrantedAuthority(user.getRole().authority())));
    }

    private static Long parseUserId(String subject) {
        try {
            return subject == null ? null : Long.valueOf(subject);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
