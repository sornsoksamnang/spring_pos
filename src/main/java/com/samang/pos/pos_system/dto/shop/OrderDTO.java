package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.OrderRefundMethod;
import com.samang.pos.pos_system.entity.OrderPayment;
import com.samang.pos.pos_system.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** An online order as staff see it. items is empty in lists, to keep them light. paidAt is set when paid in advance by KHQR. */
public record OrderDTO(Long id, String code, OrderStatus status, LocalDateTime createdAt, LocalDateTime updatedAt,
                       Long customerId, String customerName, String phone, String note, long units,
                       BigDecimal subtotal, List<OrderItemDTO> items, Long saleId, String cancelReason,
                       LocalDateTime paidAt, BigDecimal paidAmount, OrderPayment payBy,
                       LocalDateTime refundedAt, OrderRefundMethod refundMethod, String refundNote, String refundedBy) {
}
