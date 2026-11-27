package com.company.pms.user.dto;

import com.company.pms.user.domain.User;
import java.time.OffsetDateTime;

public record UserDto(
        Long id,
        String username,
        String displayName,
        String email,
        String phone,
        String globalRole,
        String status,
        Boolean mustChangePassword,
        OffsetDateTime lastLoginAt,
        OffsetDateTime createdAt) {

    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(),
                user.getPhone(), user.getGlobalRole(), user.getStatus(), user.getMustChangePassword(),
                user.getLastLoginAt(), user.getCreatedAt());
    }
}
