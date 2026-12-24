package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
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

    /** IMEI or serial numbers, one per unit, for products that track them. */
    @Size(max = 200)
    private List<String> serials;

    /** Optional dollars off this line, on top of any promotion. */
    @DecimalMin(value = "0", message = "Discount can not be negative")
    private BigDecimal discountAmount;
}
