package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.OrderPayment;
import com.samang.pos.pos_system.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * The customer's view of their order, found by its code.
 *
 * @param phone         masked except the last 3 digits, since anyone with the link can see the page
 * @param estimatedTotal subtotal plus VAT at today's rate; the receipt at collection is what counts
 * @param paidAt         when the shopper paid in advance by KHQR; null when they pay at the counter
 * @param payBy          how the shopper chose to pay at checkout
 */
public record ShopOrderDTO(String code, OrderStatus status, LocalDateTime createdAt, LocalDateTime updatedAt,
                           String customerName, String phone, String note, List<OrderItemDTO> items,
                           BigDecimal subtotal, BigDecimal taxRate, BigDecimal estimatedTotal, String cancelReason,
                           LocalDateTime paidAt, BigDecimal paidAmount, OrderPayment payBy) {
}
