package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductImportDTO {
    @NotNull(message = "Product id can not be null")
    private Long productId;
    @Min(value = 1)
    private Integer importUnit;
    @DecimalMin(value = "0.1" , message = "Price must be greater then 0")
    private BigDecimal importPrice;
}
