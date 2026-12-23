package com.samang.pos.pos_system.dto.report;

import java.math.BigDecimal;

/** @param salesAmount line totals at the price sold, before any whole-sale discount */
public record TopProductDTO(Long productId, String productName, long unitsSold, BigDecimal salesAmount, String imagePath) {
}
