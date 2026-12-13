package com.samang.pos.pos_system.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySalesDTO(LocalDate date, long numberOfSales, BigDecimal revenue) {
}
