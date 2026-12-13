package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductSoldDTO {
    @NotNull(message = "Product id can not be null")
    private Long productId;

    @NotNull(message = "Number of unit can not be null")
    @Min(value = 1, message = "Number of unit must be at least 1")
    private Integer numberOfUnit;
}
