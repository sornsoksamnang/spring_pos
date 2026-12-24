package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.dto.ProductListDTO;

import java.math.BigDecimal;

/**
 * A product as the public sees it: no barcode or cost, and the exact stock only when it's running out.
 *
 * @param originalPrice the usual price while a promotion makes price lower, else null
 * @param unitsLeft set when 5 or fewer are left, so the shop can say "Only 2 left"; null otherwise
 */
public record ShopProductDTO(Long id, String name, String brandName, String modelName, String colorName,
                             BigDecimal price, String imagePath, boolean inStock, Integer unitsLeft, BigDecimal originalPrice) {
    static final int FEW_LEFT = 5;

    public static ShopProductDTO from(ProductListDTO p) {
        int units = p.availableUnit();
        return new ShopProductDTO(p.id(), p.name(), p.brandName(), p.modelName(), p.colorName(),
                p.promoPrice() != null ? p.promoPrice() : p.salePrice(),
                p.imagePath(), units > 0, units > 0 && units <= FEW_LEFT ? units : null,
                p.promoPrice() != null ? p.salePrice() : null);
    }
}
