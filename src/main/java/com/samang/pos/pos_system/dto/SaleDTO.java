package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.ToString;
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

    /** Needed when a cashier's discount is over the limit in Settings. */
    @Valid
    @ToString.Exclude
    private ApprovalDTO discountApproval;

    /** Split payment: parts paid by card or QR. paymentMethod pays what is left. */
    private List<@Valid PaymentPartDTO> otherPayments;

    /** Customer points to spend on this sale. */
    @Min(value = 0, message = "Points can not be negative")
    private Integer redeemPoints;

    /** A unique id made by the till. Sending the same sale again returns the first one instead of selling twice. */
    @Size(max = 64)
    private String clientId;

    /** The sale was made while the till had no connection, at saleDate. */
    private boolean offline;

    /** The total the till showed; when given and different, nothing is sold. */
    private BigDecimal expectedTotal;

    /** Set by the server: order prices, by product id. */
    @JsonIgnore
    private Map<Long, BigDecimal> fixedPrices;

    /** Set by the server in an exchange: value of the goods that came back, and their sale. */
    @JsonIgnore
    private BigDecimal exchangeCredit;
    @JsonIgnore
    private Long exchangeOfSaleId;

    /** Set by the server for an order accepted earlier: a product discontinued since can still be handed over. */
    @JsonIgnore
    private boolean fromOrder;
}
