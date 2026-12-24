package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Goods that come back, and the sale of what the customer takes instead. */
public record ExchangeRequestDTO(@NotNull(message = "Choose what comes back") @Valid RefundRequestDTO returned,
                                 @NotNull(message = "Choose what the customer takes") @Valid SaleDTO sale) {
}
