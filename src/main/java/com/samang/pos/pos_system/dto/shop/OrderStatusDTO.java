package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param reason required when cancelling; the customer sees it */
public record OrderStatusDTO(@NotNull(message = "Status is required") OrderStatus status,
                             @Size(max = 255) String reason) {
}
