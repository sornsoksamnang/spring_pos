package com.samang.pos.pos_system.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopRegisterDTO(
        @NotBlank(message = "Your name is required") @Size(max = 100, message = "Your name can be at most 100 characters") String name,
        @NotBlank(message = "Your phone number is required") @Size(max = 40) String phone,
        @NotBlank(message = "Choose a password")
        @Size(min = 8, max = 100, message = "The password must be 8 to 100 characters") String password) {
}
