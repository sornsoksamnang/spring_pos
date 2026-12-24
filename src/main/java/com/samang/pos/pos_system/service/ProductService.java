package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.dto.StockAdjustmentDTO;
import com.samang.pos.pos_system.dto.StockMovementDTO;
import com.samang.pos.pos_system.dto.shop.ShopFilter;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface ProductService {
    Product createProduct(Product product);

    /** Creates the product (and any new brand, model or colour), sets its price and records opening stock. */
    ProductListDTO create(NewProductDTO request, AppUser user);
    Product getById(Long id);

    /** Adds received stock and writes it in the stock history as done by user (may be null). */
    ProductImportHistory importProduct(ProductImportDTO productImportDTO, AppUser user);

    ProductImportHistory importProduct(ProductImportDTO productImportDTO);

    /** Exact match on barcode or SKU, for the scanner. */
    ProductListDTO findByBarcode(String barcode);

    /** Sets or, when blank, removes a product's barcode. Each barcode belongs to one product only. */
    ProductListDTO setBarcode(Long productId, String barcode);

    /** Corrects stock by hand (damaged, lost, found, counted) and records why. */
    StockMovementDTO adjustStock(Long productId, StockAdjustmentDTO dto, AppUser user);

    /** Every stock change for a product, newest first. */
    Page<StockMovementDTO> movements(Long productId, Pageable pageable);

    void setSalePrice(Long productId, BigDecimal price);

    /** Search by product, brand, model or color name; newest catalogue order is by name. */
    default Page<ProductListDTO> search(String query, boolean inStockOnly, Pageable pageable) {
        return search(query, inStockOnly, false, pageable);
    }

    /** As search; withDiscontinued also lists products no longer sold. */
    Page<ProductListDTO> search(String query, boolean inStockOnly, boolean withDiscontinued, Pageable pageable);

    /** Discontinues a product, or puts it back on sale. */
    ProductListDTO setActive(Long productId, boolean active);

    /** Like search, but only products with a price: what the public shop may show. */
    Page<ProductListDTO> searchForShop(String query, Pageable pageable);

    /** The public shop's list: priced products only, narrowed and sorted as the shopper chose. */
    Page<ProductListDTO> searchForShop(ShopFilter filter, Pageable pageable);

    /** Every priced colour of the product's model, the product itself included. */
    List<ProductListDTO> shopVariants(Long productId);
}
