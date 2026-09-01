package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.PriceDTO;
import com.samang.pos.pos_system.dto.ProductDTO;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.mapper.ProductMapper;
import com.samang.pos.pos_system.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequiredArgsConstructor
@RequestMapping("sales")
public class SaleController {
    private final ProductService productService;


    @PostMapping
    public ResponseEntity<?> createBrand(@RequestBody SaleDTO saleDTO) {

        return ResponseEntity.ok().build() ;
    }


}
