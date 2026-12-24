package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** A sale to put aside. cart is whatever the till needs to show it again. */
public record HoldSaleDTO(@NotBlank(message = "Give it a name, e.g. the customer") @Size(max = 100) String label,
        @NotBlank @Size(max = 20000, message = "This sale is too large to hold") String cart,
        @NotNull @Min(1) Integer itemCount, @NotNull @DecimalMin("0") BigDecimal total) {
}
