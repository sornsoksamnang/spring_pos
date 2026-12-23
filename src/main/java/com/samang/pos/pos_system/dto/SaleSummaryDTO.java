package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.SaleStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One row in the sales history list. */
public record SaleSummaryDTO(Long saleId, LocalDateTime saleDate, String cashierName, long itemCount,
                             BigDecimal totalAmount, PaymentMethod paymentMethod, SaleStatus status,
                             BigDecimal refundedAmount, String customerName) {
}
