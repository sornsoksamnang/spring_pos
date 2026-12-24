package com.samang.pos.pos_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A sale put aside. cart is only filled in when it is resumed. */
public record HeldSaleDTO(Long id, String label, String cart, int itemCount, BigDecimal total, String userName, LocalDateTime createdAt) {
}
