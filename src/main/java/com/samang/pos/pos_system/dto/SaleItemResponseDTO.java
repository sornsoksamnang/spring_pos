package com.samang.pos.pos_system.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaleItemResponseDTO {
    private Long productId;
    private String productName;
    private Integer unit;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    /** The product's photo path, or null. */
    private String imagePath;
}
