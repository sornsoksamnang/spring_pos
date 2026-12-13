package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.*;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.mapper.BrandMapper;
import com.samang.pos.pos_system.mapper.ModelMapper;
import com.samang.pos.pos_system.mapper.ProductMapper;
import com.samang.pos.pos_system.service.BrandService;
import com.samang.pos.pos_system.service.ModelService;
import com.samang.pos.pos_system.service.ProductService;
import com.samang.pos.pos_system.util.Pagination;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;


@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequiredArgsConstructor
@RequestMapping("products")
public class ProductController {
    private final ProductService productService;
    private final ProductMapper productMapper;


    /** Catalogue search for the till. */
    @GetMapping
    @Parameters({
            @Parameter(name = "_page", description = "Page number (default 1)", example = "1"),
            @Parameter(name = "_limit", description = "Page size (default 24)", example = "24")
    })
    public ResponseEntity<PageDTO> search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "inStock", defaultValue = "false") boolean inStock,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "24") int limit) {
        return ResponseEntity.ok(new PageDTO(
                productService.search(q, inStock, Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    @GetMapping("{productId}")
    public ResponseEntity<ProductListDTO> getById(@PathVariable("productId") Long productId) {
        return ResponseEntity.ok(ProductListDTO.from(productService.getById(productId)));
    }

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<?> createBrand(@RequestBody ProductDTO productDTO) {
        Product product = productMapper.toProduct(productDTO);
        product = productService.createProduct(product);
        return ResponseEntity.ok(product);
    }

    @PostMapping("importProducts")
    public ResponseEntity<?> importProduct(@Valid @RequestBody ProductImportDTO productImportDTO){
        ProductImportHistory productImportHistory = productService.importProduct(productImportDTO);
        return ResponseEntity.ok(productImportHistory);
    }

    @PostMapping("{productId}/setSalePrice")
    public ResponseEntity<?> setSalePrice(@PathVariable("productId") Long productId,@RequestBody PriceDTO priceDTO){
        productService.setSalePrice(productId,priceDTO.getPrice());
        return ResponseEntity.ok().build();
    }
}
