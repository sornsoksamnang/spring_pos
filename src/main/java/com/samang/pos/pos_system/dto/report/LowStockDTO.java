package com.samang.pos.pos_system.dto.report;

import java.math.BigDecimal;

public record LowStockDTO(Long productId, String productName, int availableUnit, BigDecimal salePrice, String imagePath) {
}
