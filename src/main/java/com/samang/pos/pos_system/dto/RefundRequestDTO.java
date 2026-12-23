package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Which units of a sale to give back, and why. */
public record RefundRequestDTO(
        @NotEmpty(message = "Choose at least one item to refund") List<@Valid ProductSoldDTO> items,
        @NotBlank(message = "A reason is required") @Size(max = 255) String reason) {
}
