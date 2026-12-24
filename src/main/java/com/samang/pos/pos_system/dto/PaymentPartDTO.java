package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Part of a sale paid by CARD or QR, next to the main payment method, which pays the rest. */
public record PaymentPartDTO(
        @NotNull(message = "Choose how this part is paid") PaymentMethod method,
        @NotNull(message = "Amount is required") @Digits(integer = 10, fraction = 2, message = "Amount can have at most 2 decimals")
        @DecimalMin(value = "0.01", message = "Each part must be more than 0") BigDecimal amount,
        Long khqrPaymentId) {
}
