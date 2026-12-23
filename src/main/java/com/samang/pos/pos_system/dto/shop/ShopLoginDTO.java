package com.samang.pos.pos_system.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopLoginDTO(
        @NotBlank(message = "Your phone number is required") @Size(max = 40) String phone,
        @NotBlank(message = "Your password is required") @Size(max = 100) String password) {
}
