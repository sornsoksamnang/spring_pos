package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/** How the customer paid when collecting: the same choices as at the register. */
public record CompleteOrderDTO(
        PaymentMethod paymentMethod,
        @DecimalMin(value = "0", message = "Amount paid can not be negative") BigDecimal amountPaid,
        @DecimalMin(value = "0", message = "Riel paid can not be negative") BigDecimal amountPaidKhr,
        @DecimalMin(value = "0", message = "Discount can not be negative") BigDecimal discountAmount,
        @DecimalMin(value = "0") @DecimalMax(value = "100") BigDecimal discountPercent) {
}
