package com.samang.pos.pos_system.dto.shop;

import java.util.Map;
import java.util.List;
import com.samang.pos.pos_system.dto.PaymentPartDTO;
import jakarta.validation.Valid;
import com.samang.pos.pos_system.dto.ApprovalDTO;
import com.samang.pos.pos_system.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/**
 * How the customer paid when collecting: the same choices as at the register.
 *
 * @param serials IMEI numbers by product id, for products that track them
 */
public record CompleteOrderDTO(
        PaymentMethod paymentMethod,
        @DecimalMin(value = "0", message = "Amount paid can not be negative") BigDecimal amountPaid,
        @DecimalMin(value = "0", message = "Riel paid can not be negative") BigDecimal amountPaidKhr,
        @DecimalMin(value = "0", message = "Discount can not be negative") BigDecimal discountAmount,
        @DecimalMin(value = "0") @DecimalMax(value = "100") BigDecimal discountPercent,
        @Valid ApprovalDTO discountApproval,
        List<@Valid PaymentPartDTO> otherPayments,
        Map<Long, List<String>> serials) {
    public CompleteOrderDTO(PaymentMethod paymentMethod, BigDecimal amountPaid, BigDecimal amountPaidKhr,
                            BigDecimal discountAmount, BigDecimal discountPercent) {
        this(paymentMethod, amountPaid, amountPaidKhr, discountAmount, discountPercent, null, null, null);
    }
}
