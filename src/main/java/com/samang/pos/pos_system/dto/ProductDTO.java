package com.samang.pos.pos_system.dto;

import lombok.Data;

@Data
public class ProductDTO {
    private Long modelId;
    private Long colorId;
    /** Optional barcode or SKU. */
    private String barcode;
}
