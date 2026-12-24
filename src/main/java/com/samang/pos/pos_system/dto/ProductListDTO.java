package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Product;

import java.math.BigDecimal;

/**
 * @param availableUnit units in all branches together
 * @param branchUnit    units in the branch of whoever asked
 * @param promoPrice    today's price when a promotion is running, else null
 */
public record ProductListDTO(Long id, String name, Long brandId, String brandName, String modelName, String colorName,
                             int availableUnit, int branchUnit, BigDecimal salePrice, BigDecimal promoPrice, String promoName,
                             String imagePath, String barcode, boolean active, boolean tracksSerial, Integer warrantyMonths) {
    public static ProductListDTO from(Product p) {
        var model = p.getModel();
        var brand = model != null ? model.getBrand() : null;
        int units = p.getAvailableUnit() == null ? 0 : p.getAvailableUnit();
        return new ProductListDTO(p.getId(), p.getName(), brand != null ? brand.getId() : null, brand != null ? brand.getName() : null,
                model != null ? model.getName() : null, p.getColor() != null ? p.getColor().getName() : null,
                units, units, p.getSalePrice(), null, null,
                p.getImagePath(), p.getBarcode(), p.isActive(), p.isTracksSerial(), p.getWarrantyMonths());
    }

    public ProductListDTO inBranch(int units) {
        return new ProductListDTO(id, name, brandId, brandName, modelName, colorName, availableUnit, units, salePrice,
                promoPrice, promoName, imagePath, barcode, active, tracksSerial, warrantyMonths);
    }

    public ProductListDTO promoted(BigDecimal price, String promotion) {
        return new ProductListDTO(id, name, brandId, brandName, modelName, colorName, availableUnit, branchUnit, salePrice,
                price, promotion, imagePath, barcode, active, tracksSerial, warrantyMonths);
    }
}
