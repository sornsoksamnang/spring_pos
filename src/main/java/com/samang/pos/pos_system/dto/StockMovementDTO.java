package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.MovementType;

import java.time.LocalDateTime;

public record StockMovementDTO(Long id, MovementType type, int quantity, int balanceAfter, LocalDateTime createdAt,
                               String userName, String note, Long referenceId, String branchName) {
}
