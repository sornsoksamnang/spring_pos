package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.PurchaseStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** A purchase order; items are left out of lists. */
public record PurchaseOrderDTO(Long id, Long supplierId, String supplierName, PurchaseStatus status, String note, String createdBy, LocalDateTime createdAt,
        BigDecimal total, List<Item> items) {
    public record Item(Long id, Long productId, String productName, boolean tracksSerial, int quantity, int received, BigDecimal unitCost) {
    }
}
