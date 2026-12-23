package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaleDTO {
    @NotEmpty(message = "A sale needs at least one product")
    private List<@Valid ProductSoldDTO> productSold;

    /** Optional; defaults to now. */
    private LocalDateTime saleDate;

    /** Optional fixed discount on the whole sale. Can not be combined with discountPercent. */
    @DecimalMin(value = "0", message = "Discount can not be negative")
    private BigDecimal discountAmount;

    /** Optional percentage discount on the whole sale, 0 to 100. */
    @DecimalMin(value = "0", message = "Discount percent can not be negative")
    @DecimalMax(value = "100", message = "Discount percent can not be more than 100")
    private BigDecimal discountPercent;

    /** Defaults to CASH. */
    private PaymentMethod paymentMethod;

    /** Money received. Required for CASH; for CARD and QR it is the total. */
    @DecimalMin(value = "0", message = "Amount paid can not be negative")
    private BigDecimal amountPaid;

    /** Riel handed over for a cash sale, alone or with dollars in amountPaid. */
    @DecimalMin(value = "0", message = "Riel paid can not be negative")
    private BigDecimal amountPaidKhr;

    /** Optional: who bought it. */
    private Long customerId;

    /**
     * For a QR sale paid by Bakong KHQR: the payment from POST /payments/khqr, once it is PAID.
     * It must be for exactly the sale's total and can pay for one sale only.
     */
    private Long khqrPaymentId;
}
