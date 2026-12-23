package com.samang.pos.pos_system.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopNameDTO(
        @NotBlank(message = "Your name is required") @Size(max = 100, message = "Your name can be at most 100 characters") String name) {
}
