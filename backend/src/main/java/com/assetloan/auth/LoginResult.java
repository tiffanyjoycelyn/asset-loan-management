package com.assetloan.auth;

import com.assetloan.auth.dto.UserResponse;
import com.assetloan.security.IssuedToken;

public record LoginResult(UserResponse user, IssuedToken token) {
}
