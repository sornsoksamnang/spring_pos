package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerRequestDTO(
        @NotBlank(message = "Customer name is required") @Size(max = 100) String name,
        @Size(max = 40) String phone) {
}
