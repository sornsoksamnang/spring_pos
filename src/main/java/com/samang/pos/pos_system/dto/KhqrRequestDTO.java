package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** A KHQR for the sale being rung up: its total, in dollars. */
public record KhqrRequestDTO(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "A KHQR needs an amount of at least $0.01")
        @DecimalMax(value = "100000", message = "A KHQR can be for at most $100,000") BigDecimal amount) {
}
