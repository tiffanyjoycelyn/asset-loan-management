package com.assetloan.auth.dto;

import com.assetloan.security.AuthUser;
import com.assetloan.user.Role;
import com.assetloan.user.User;

public record UserResponse(Long id, String username, String fullName, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole());
    }

    public static UserResponse from(AuthUser user) {
        return new UserResponse(user.id(), user.username(), user.fullName(), user.role());
    }
}
