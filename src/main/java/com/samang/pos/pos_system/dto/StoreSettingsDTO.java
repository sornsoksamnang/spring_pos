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
 * @param pointsPerDollar points a customer earns per dollar paid; 0 turns points off
 * @param pointValue      dollars one point takes off
 * @param maxCashierDiscount percent a cashier may take off without an admin; left as it is when missing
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
        @DecimalMin(value = "0", message = "The cashier discount limit can not be negative")
        @DecimalMax(value = "100", message = "The cashier discount limit can not be more than 100%") BigDecimal maxCashierDiscount,
        @DecimalMin(value = "0", message = "Points per dollar can not be negative")
        @DecimalMax(value = "1000", message = "Points per dollar can be at most 1000") BigDecimal pointsPerDollar,
        @DecimalMin(value = "0.0001", message = "A point must be worth something")
        @DecimalMax(value = "100", message = "A point can be worth at most $100") BigDecimal pointValue,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY) LocalDateTime updatedAt) {

    public StoreSettingsDTO(String storeName, String address, String phone, String receiptFooter,
                            BigDecimal taxRate, BigDecimal exchangeRate, LocalDateTime updatedAt) {
        this(storeName, address, phone, receiptFooter, taxRate, exchangeRate, null, null, null, updatedAt);
    }

    public static StoreSettingsDTO from(StoreSettings s) {
        return new StoreSettingsDTO(s.getStoreName(), s.getAddress(), s.getPhone(), s.getReceiptFooter(),
                s.getTaxRate(), s.getExchangeRate(), s.getMaxCashierDiscount(),
                s.getPointsPerDollar(), s.getPointValue(), s.getUpdatedAt());
    }
}
