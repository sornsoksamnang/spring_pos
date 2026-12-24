package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.serviceImpl.ProductViews;
import com.samang.pos.pos_system.dto.ProductActiveDTO;
import com.samang.pos.pos_system.dto.*;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.mapper.BrandMapper;
import com.samang.pos.pos_system.mapper.ModelMapper;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.BrandService;
import com.samang.pos.pos_system.service.ModelService;
import com.samang.pos.pos_system.service.ProductImageService;
import com.samang.pos.pos_system.service.ProductService;
import com.samang.pos.pos_system.util.Pagination;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.samang.pos.pos_system.entity.ProductImage;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;


@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequiredArgsConstructor
@RequestMapping("products")
public class ProductController {
    private final ProductService productService;
    private final CurrentUser currentUser;
    private final ProductImageService productImageService;
    private final ProductViews views;


    /** Catalogue search for the till. */
    @GetMapping
    @Parameters({
            @Parameter(name = "_page", description = "Page number (default 1)", example = "1"),
            @Parameter(name = "_limit", description = "Page size (default 24)", example = "24")
    })
    public ResponseEntity<PageDTO> search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "inStock", defaultValue = "false") boolean inStock,
            @RequestParam(name = "discontinued", defaultValue = "false") boolean discontinued,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "24") int limit) {
        return ResponseEntity.ok(new PageDTO(
                views.forStaff(productService.search(q, inStock, discontinued, Pagination.getPageable(page, Math.min(limit, 100))), currentUser.get())));
    }

    /** For the scanner: the product with exactly this barcode or SKU, or 404. */
    @GetMapping("barcode/{barcode}")
    public ResponseEntity<ProductListDTO> findByBarcode(@PathVariable("barcode") String barcode) {
        return ResponseEntity.ok(views.forStaff(productService.findByBarcode(barcode), currentUser.get()));
    }

    @PutMapping("{productId}/barcode")
    public ResponseEntity<ProductListDTO> setBarcode(@PathVariable("productId") Long productId, @Valid @RequestBody BarcodeDTO dto) {
        return ResponseEntity.ok(productService.setBarcode(productId, dto.barcode()));
    }

    /** Admin only: discontinue a product, or put it back on sale. */
    @PutMapping("{productId}/active")
    public ResponseEntity<ProductListDTO> setActive(@PathVariable("productId") Long productId, @Valid @RequestBody ProductActiveDTO dto) {
        return ResponseEntity.ok(productService.setActive(productId, dto.active()));
    }

    /** Correct stock by hand, e.g. -1 for a damaged unit. */
    @PostMapping("{productId}/adjust")
    public ResponseEntity<StockMovementDTO> adjustStock(@PathVariable("productId") Long productId,
                                                        @Valid @RequestBody StockAdjustmentDTO dto) {
        return ResponseEntity.ok(productService.adjustStock(productId, dto, currentUser.get()));
    }

    /** Admin only: the product's stock history, newest first. */
    @GetMapping("{productId}/movements")
    public ResponseEntity<PageDTO> movements(
            @PathVariable("productId") Long productId,
            @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "20") int limit) {
        return ResponseEntity.ok(new PageDTO(productService.movements(productId, Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    @GetMapping("{productId}")
    public ResponseEntity<ProductListDTO> getById(@PathVariable("productId") Long productId) {
        return ResponseEntity.ok(views.forStaff(ProductListDTO.from(productService.getById(productId)), currentUser.get()));
    }

    /** Creates a product in one step; see {@link NewProductDTO} for what can be given. */
    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<ProductListDTO> create(@Valid @RequestBody NewProductDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request, currentUser.get()));
    }

    @PostMapping("importProducts")
    public ResponseEntity<?> importProduct(@Valid @RequestBody ProductImportDTO productImportDTO){
        ProductImportHistory productImportHistory = productService.importProduct(productImportDTO, currentUser.get());
        return ResponseEntity.ok(productImportHistory);
    }

    @PostMapping("{productId}/setSalePrice")
    public ResponseEntity<?> setSalePrice(@PathVariable("productId") Long productId,@RequestBody PriceDTO priceDTO){
        productService.setSalePrice(productId,priceDTO.getPrice());
        return ResponseEntity.ok().build();
    }

    /** Admin only: upload or replace the product's photo (multipart field "file"; JPEG, PNG, WebP or GIF, max 2 MB). */
    @PostMapping(path = "{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductListDTO> uploadImage(@PathVariable("productId") Long productId,
                                                      @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(productImageService.upload(productId, file));
    }

    /** Public, so the register and the online shop can show it in an <img> tag. */
    @GetMapping("{productId}/image")
    public ResponseEntity<byte[]> getImage(@PathVariable("productId") Long productId) {
        ProductImage image = productImageService.get(productId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                // The URL carries ?v=<upload time>, so a cached copy is never stale.
                .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.getData());
    }

    /** Admin only: remove the product's photo. */
    @DeleteMapping("{productId}/image")
    public ResponseEntity<ProductListDTO> deleteImage(@PathVariable("productId") Long productId) {
        return ResponseEntity.ok(productImageService.remove(productId));
    }
}
