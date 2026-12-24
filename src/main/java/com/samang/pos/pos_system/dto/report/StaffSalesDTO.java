package com.samang.pos.pos_system.dto.report;

import java.math.BigDecimal;

/** Sales by one cashier in one branch, before refunds, voids left out. */
public record StaffSalesDTO(String branchName, String cashierName, long numberOfSales, BigDecimal salesTotal) {
}
