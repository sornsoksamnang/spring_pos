package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Stock to order from a supplier. */
public record NewPurchaseOrderDTO(@NotNull(message = "Choose a supplier") Long supplierId, @Size(max = 255) String note,
        @NotEmpty(message = "Add at least one product") @Size(max = 200) List<@Valid Line> lines) {
    public record Line(@NotNull(message = "Choose a product") Long productId,
                       @NotNull @Min(value = 1, message = "Quantity must be at least 1") @Max(100_000) Integer quantity,
                       @NotNull(message = "Cost is required") @DecimalMin(value = "0.01", message = "Cost must be more than 0")
                       @Digits(integer = 10, fraction = 2) BigDecimal unitCost) {
    }
}
