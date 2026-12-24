package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotNull;

public record ProductActiveDTO(@NotNull(message = "Say whether the product is on sale") Boolean active) {
}
