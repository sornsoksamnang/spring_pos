package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.Size;

/** @param barcode the new barcode or SKU; blank removes it */
public record BarcodeDTO(@Size(max = 64, message = "Barcode can not be longer than 64 characters") String barcode) {
}
