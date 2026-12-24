package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotBlank;

/** An admin's sign-in, typed at the till to allow one thing a cashier may not do alone. */
public record ApprovalDTO(@NotBlank(message = "Admin username is required") String username,
                          @NotBlank(message = "Admin password is required") String password) {
    @Override
    public String toString() {
        return "ApprovalDTO[username=" + username + "]";
    }
}
