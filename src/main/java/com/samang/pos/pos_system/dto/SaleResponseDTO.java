package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.SaleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** A receipt. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaleResponseDTO {
    private Long saleId;
    private LocalDateTime saleDate;
    private String cashierName;
    private List<SaleItemResponseDTO> items;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    /** The admin who allowed a discount above the cashier limit, or null. */
    private String discountApprovedBy;
    private BigDecimal totalAmount;
    private PaymentMethod paymentMethod;
    private BigDecimal amountPaid;
    private BigDecimal changeAmount;
    private SaleStatus status;
    /** VAT percent and amount; the amount is already in totalAmount. */
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    /** Riel per dollar at the time of the sale, and the riel figures worked out from it (to the nearest 100). */
    private BigDecimal exchangeRate;
    private BigDecimal totalKhr;
    private BigDecimal amountPaidKhr;
    private BigDecimal changeKhr;
    /** How it was paid: more than one row for a split payment. */
    private List<PaymentPartDTO> payments;
    private Integer pointsEarned;
    private Integer pointsRedeemed;
    private BigDecimal pointsDiscount;
    /** The customer's points now. */
    private Integer customerPoints;
    private String branchName;
    /** The sale whose goods came back in exchange for this one. */
    private Long exchangeOfSaleId;
    private Long customerId;
    private String customerName;
    private String customerPhone;
    private BigDecimal refundedAmount;
    private List<RefundDTO> refunds;
}
