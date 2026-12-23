package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReasonDTO(@NotBlank(message = "A reason is required") @Size(max = 255) String reason) {
}
