package com.samang.pos.pos_system.dto;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param quantity units to add (above 0) or take away (below 0), e.g. -1 for a broken phone */
public record StockAdjustmentDTO(
        @NotNull(message = "Quantity is required") Integer quantity,
        @NotBlank(message = "A reason is required") @Size(max = 255) String reason,
        List<String> serials) {
    public StockAdjustmentDTO(Integer quantity, String reason) {
        this(quantity, reason, null);
    }

}
