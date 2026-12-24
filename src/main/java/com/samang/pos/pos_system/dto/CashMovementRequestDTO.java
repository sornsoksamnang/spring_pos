package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.CashMovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Dollars put in (IN) or taken out (OUT) of the drawer, and why. */
public record CashMovementRequestDTO(
        @NotNull(message = "Choose cash in or cash out") CashMovementType type,
        @NotNull(message = "Amount is required")
        @Digits(integer = 10, fraction = 2, message = "Amount can have at most 2 decimals")
        @DecimalMin(value = "0.01", message = "Amount must be more than 0") BigDecimal amount,
        @NotBlank(message = "A reason is required") @Size(max = 255) String reason) {
}
