package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** What arrived of a purchase order. */
public record ReceivePurchaseDTO(@NotEmpty(message = "Enter what arrived") List<@Valid Line> lines) {
    public record Line(@NotNull Long itemId, @NotNull @Min(value = 1, message = "Quantity must be at least 1") Integer quantity,
                       @Size(max = 500) List<String> serials) {
    }
}
