package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** The cash counted in the drawer at the end, by currency. */
public record CloseShiftDTO(
        @DecimalMin(value = "0", message = "Counted dollars can not be negative") BigDecimal countedUsd,
        @DecimalMin(value = "0", message = "Counted riel can not be negative") BigDecimal countedKhr,
        @Size(max = 255) String note) {
}
