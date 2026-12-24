package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Counted units of some products in your branch; stock is corrected where it differs. */
public record StockCountDTO(@NotEmpty(message = "Count at least one product") @Size(max = 500) List<@Valid Line> lines, @Size(max = 200) String note) {
    public record Line(@NotNull Long productId, @NotNull @Min(value = 0, message = "A count can not be negative") Integer counted,
                       List<String> serials) {
    }
}
