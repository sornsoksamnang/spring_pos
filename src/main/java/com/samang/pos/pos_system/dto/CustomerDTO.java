package com.samang.pos.pos_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @param visits     sales to this customer, voids left out
 * @param totalSpent what those sales came to after refunds
 */
public record CustomerDTO(Long id, String name, String phone, LocalDateTime createdAt,
                          long visits, BigDecimal totalSpent, LocalDateTime lastVisit, int points) {
}
