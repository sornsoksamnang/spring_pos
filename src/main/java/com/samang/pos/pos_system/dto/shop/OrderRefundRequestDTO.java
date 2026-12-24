package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.OrderRefundMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param note e.g. the bank transfer's reference */
public record OrderRefundRequestDTO(@NotNull(message = "Choose how the money was given back") OrderRefundMethod method,
                                    @Size(max = 255) String note) {
}
