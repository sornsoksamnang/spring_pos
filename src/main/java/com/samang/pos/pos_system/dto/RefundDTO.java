package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.RefundKind;

import com.samang.pos.pos_system.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RefundDTO(Long id, LocalDateTime refundDate, RefundKind kind, String reason, String userName,
                        BigDecimal amount, BigDecimal taxAmount, List<RefundItemDTO> items,
                        PaymentMethod method) {
}
