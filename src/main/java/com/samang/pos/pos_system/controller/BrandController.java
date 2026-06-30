package com.samang.pos.pos_system.controller;

import java.util.Map;

import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.entity.Brand;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.samang.pos.pos_system.dto.BrandDTO;
import com.samang.pos.pos_system.mapper.BrandMapper;
import com.samang.pos.pos_system.service.BrandService;


@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("brands")
public class BrandController {
    @Autowired
    private BrandService brandService;

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<?> createBrand(@RequestBody BrandDTO brandDTO) {
        Brand brand = BrandMapper.INSTANCE.toBrand(brandDTO);
        brand = brandService.createBrand(brand);
        return ResponseEntity.ok(BrandMapper.INSTANCE.toBrandDTO(brand));
    }

    @GetMapping("{id}")
    public ResponseEntity<?> getOnebrand(@PathVariable("id") Integer id) {
        return ResponseEntity.ok(BrandMapper.INSTANCE.toBrandDTO(brandService.getBrandById(id)));
    }

    @PutMapping("{id}")
    public ResponseEntity<?> updateBrand(@PathVariable("id") Integer id, @RequestBody BrandDTO brandDTO) {
        Brand updatedBrand = brandService.updateBrand(id, BrandMapper.INSTANCE.toBrand(brandDTO));
        return ResponseEntity.ok(BrandMapper.INSTANCE.toBrandDTO(updatedBrand));
    }

    @GetMapping
    public ResponseEntity<?> getByName(@RequestParam Map<String, String> params) {
        Page<BrandDTO> page = brandService.getBrands(params)
                .map(BrandMapper.INSTANCE::toBrandDTO);
        PageDTO pageDTO = new PageDTO(page);
        return ResponseEntity.ok(pageDTO);
    }
}
