package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.SerialStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One phone found by its IMEI. */
public record SerialUnitDTO(String serial, SerialStatus status, Long productId, String productName, String branchName,
        Long saleId, LocalDateTime saleDate, String customerName, LocalDate warrantyUntil, boolean underWarranty) {
}
