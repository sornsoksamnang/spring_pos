package com.samang.pos.pos_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dollars throughout. For an open shift, expectedCash is what the drawer should hold right now;
 * counted and difference are only set once it is closed (difference above 0 means over, below 0 short).
 */
public record ShiftDTO(Long id, Long cashierId, String cashierName, LocalDateTime openedAt, LocalDateTime closedAt,
                       BigDecimal openingCash, long numberOfSales, BigDecimal salesTotal, BigDecimal cashSales,
                       BigDecimal cashRefunds, BigDecimal cashIn, BigDecimal cashOut, BigDecimal expectedCash, BigDecimal countedUsd, BigDecimal countedKhr,
                       BigDecimal countedCash, BigDecimal difference, BigDecimal exchangeRate, String note) {
}
