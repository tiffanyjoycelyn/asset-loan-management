package com.assetloan.security;

import java.time.Duration;
import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt, Duration ttl) {

    @Override
    public String toString() {
        return "IssuedToken[value=***, expiresAt=" + expiresAt + "]";
    }
}
