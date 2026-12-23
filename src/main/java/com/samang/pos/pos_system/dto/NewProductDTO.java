package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Everything needed to put a new product on the shelf in one go.
 * <p>
 * Give either {@code modelId}, or a brand ({@code brandId} or {@code brandName}) and a {@code modelName};
 * either {@code colorId} or {@code colorName}. Names that don't exist yet are created, matching existing ones
 * without regard to case so "samsung" doesn't become a second Samsung.
 *
 * @param name what to call it; leave empty to use the model and colour, e.g. "iPhone 15 Black"
 * @param openingStock units on hand now; recorded as received stock, at {@code unitCost} each if given
 */
public record NewProductDTO(
        Long modelId,
        Long brandId,
        @Size(max = 50, message = "Brand name can be at most 50 characters") String brandName,
        @Size(max = 50, message = "Model name can be at most 50 characters") String modelName,
        Long colorId,
        @Size(max = 50, message = "Colour name can be at most 50 characters") String colorName,
        @DecimalMin(value = "0.01", message = "Price must be more than 0") BigDecimal salePrice,
        @Min(value = 0, message = "Opening stock can not be negative")
        @Max(value = 100_000, message = "Opening stock looks too large") Integer openingStock,
        @DecimalMin(value = "0.01", message = "Cost must be more than 0") BigDecimal unitCost,
        @Size(max = 64, message = "Barcode can be at most 64 characters") String barcode,
        @Size(max = 255, message = "Photo link can be at most 255 characters") String imagePath,
        @Size(max = 100, message = "Product name can be at most 100 characters") String name) {
}
