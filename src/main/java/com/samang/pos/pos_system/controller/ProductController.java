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
