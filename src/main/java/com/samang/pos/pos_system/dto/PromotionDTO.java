package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Promotion;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A percent off one product, one brand, or everything (both ids empty), from startsOn to endsOn, both included. */
public record PromotionDTO(Long id, @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @NotNull(message = "Percent is required") @DecimalMin(value = "0.01", message = "Percent must be more than 0")
        @DecimalMax(value = "99", message = "Percent can be at most 99") @Digits(integer = 2, fraction = 2) BigDecimal percent,
        Long brandId, String brandName, Long productId, String productName,
        @NotNull(message = "Start date is required") LocalDate startsOn, @NotNull(message = "End date is required") LocalDate endsOn, Boolean active) {
    public static PromotionDTO from(Promotion p) {
        return new PromotionDTO(p.getId(), p.getName(), p.getPercent(),
                p.getBrand() == null ? null : p.getBrand().getId(), p.getBrand() == null ? null : p.getBrand().getName(),
                p.getProduct() == null ? null : p.getProduct().getId(), p.getProduct() == null ? null : p.getProduct().getName(),
                p.getStartsOn(), p.getEndsOn(), p.isActive());
    }
}
