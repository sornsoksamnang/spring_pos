package com.samang.pos.pos_system.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopPasswordDTO(
        @NotBlank(message = "Enter your current password") @Size(max = 100) String currentPassword,
        @NotBlank(message = "Choose a new password")
        @Size(min = 8, max = 100, message = "The new password must be 8 to 100 characters") String newPassword) {
}
