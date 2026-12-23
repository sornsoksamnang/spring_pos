package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.StoreSettings;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @param taxRate      VAT percent added on top of the price after discount, 0 for none
 * @param exchangeRate riel for one US dollar
 */
public record StoreSettingsDTO(
        @NotBlank(message = "Store name is required") @Size(max = 120) String storeName,
        @Size(max = 255) String address,
        @Size(max = 40) String phone,
        @Size(max = 255) String receiptFooter,
        @NotNull(message = "Tax rate is required")
        @DecimalMin(value = "0", message = "Tax rate can not be negative")
        @DecimalMax(value = "30", message = "Tax rate can not be more than 30%") BigDecimal taxRate,
        @NotNull(message = "Exchange rate is required")
        @DecimalMin(value = "1", message = "Exchange rate must be at least 1") BigDecimal exchangeRate,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY) LocalDateTime updatedAt) {

    public static StoreSettingsDTO from(StoreSettings s) {
        return new StoreSettingsDTO(s.getStoreName(), s.getAddress(), s.getPhone(), s.getReceiptFooter(),
                s.getTaxRate(), s.getExchangeRate(), s.getUpdatedAt());
    }
}
