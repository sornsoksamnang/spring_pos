package com.samang.pos.pos_system.dto;


/** How a counted product differed. */
public record StockCountResultDTO(Long productId, String productName, int expected, int counted, int difference) {
}
