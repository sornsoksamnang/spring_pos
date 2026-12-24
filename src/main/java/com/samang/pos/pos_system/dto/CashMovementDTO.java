package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.CashMovementType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CashMovementDTO(Long id, CashMovementType type, BigDecimal amount, String reason, String userName,
                              LocalDateTime createdAt) {
}
