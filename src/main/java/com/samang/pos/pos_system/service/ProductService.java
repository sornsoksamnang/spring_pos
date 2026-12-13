package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;

import java.math.BigDecimal;

public interface ProductService {
    Product createProduct(Product product);
    Product getById(Long id);

    ProductImportHistory importProduct(ProductImportDTO productImportDTO) ;

    void setSalePrice(Long productId, BigDecimal price);

    /** Search by product, brand, model or color name; newest catalogue order is by name. */
    Page<ProductListDTO> search(String query, boolean inStockOnly, Pageable pageable);
}
