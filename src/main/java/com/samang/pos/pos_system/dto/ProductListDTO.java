package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Product;

import java.math.BigDecimal;

public record ProductListDTO(Long id, String name, String brandName, String modelName, String colorName,
                             int availableUnit, BigDecimal salePrice, String imagePath, String barcode) {
    public static ProductListDTO from(Product p) {
        var model = p.getModel();
        return new ProductListDTO(p.getId(), p.getName(),
                model != null && model.getBrand() != null ? model.getBrand().getName() : null,
                model != null ? model.getName() : null,
                p.getColor() != null ? p.getColor().getName() : null,
                p.getAvailableUnit() == null ? 0 : p.getAvailableUnit(),
                p.getSalePrice(), p.getImagePath(), p.getBarcode());
    }
}
