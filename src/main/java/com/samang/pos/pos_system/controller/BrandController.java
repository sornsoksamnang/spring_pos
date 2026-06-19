package com.samang.pos.pos_system.controller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.samang.pos.pos_system.dto.BrandDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.service.BrandService;
import com.samang.pos.pos_system.util.Mapper;

@RestController
@RequestMapping("brands")


public class BrandController {
    @Autowired
    private BrandService brandService;

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<?> createBrand(@RequestBody BrandDTO brandDTO) {
        Brand brand = Mapper.toBrand(brandDTO);
        brand = brandService.createBrand(brand);
        BrandDTO brandDTOResponse = Mapper.toBrandDTO(brand);
        return ResponseEntity.ok(brandDTOResponse);
    }
    
}
