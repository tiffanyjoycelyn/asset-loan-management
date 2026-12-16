package com.assetloan.security;

import com.assetloan.user.Role;
import com.assetloan.user.User;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * Principal yang tersedia di controller lewat {@code @AuthenticationPrincipal}.
 * Selalu dibangun dari data terbaru di database, bukan dari isi token.
 */
public record AuthUser(Long id, String username, String fullName, Role role) implements AuthenticatedPrincipal {

    public static AuthUser from(User user) {
        return new AuthUser(user.getId(), user.getUsername(), user.getFullName(), user.getRole());
    }

    @Override
    public String getName() {
        return username;
    }
}
