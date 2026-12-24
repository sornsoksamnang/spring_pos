package com.samang.pos.pos_system.dto;

import java.time.LocalDate;
import java.util.List;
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
    /** Dollars off this line given by hand, and by a promotion. */
    private BigDecimal discountAmount;
    private BigDecimal promotionAmount;
    private String promotionName;
    private List<String> serials;
    private LocalDate warrantyUntil;
}
