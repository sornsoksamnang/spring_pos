package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** @param openingCash dollars in the drawer at the start, riel included at the current rate */
public record OpenShiftDTO(
        @NotNull(message = "Opening cash is required")
        @DecimalMin(value = "0", message = "Opening cash can not be negative") BigDecimal openingCash) {
}
