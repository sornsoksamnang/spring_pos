package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;

import java.time.LocalDateTime;

/** A user as the API shows it: never includes the password. */
public record UserDTO(Long id, String username, String fullName, Role role, boolean enabled, LocalDateTime createdAt,
                      Long branchId, String branchName) {
    public static UserDTO from(AppUser user) {
        return new UserDTO(user.getId(), user.getUsername(), user.getFullName(),
                user.getRole(), user.isEnabled(), user.getCreatedAt(),
                user.getBranch() == null ? null : user.getBranch().getId(), user.getBranch() == null ? null : user.getBranch().getName());
    }
}
