package com.samang.pos.pos_system.dto.shop;

import java.math.BigDecimal;

/** @param inStock staff only: how many the shop has now (null on the public view) */
public record OrderItemDTO(Long productId, String productName, int quantity, BigDecimal unitPrice, BigDecimal amount,
                           Integer inStock, String imagePath, boolean tracksSerial) {
}
