package com.samang.pos.pos_system.dto;

import java.math.BigDecimal;

public record RefundItemDTO(Long productId, String productName, int units, BigDecimal amount) {
}
