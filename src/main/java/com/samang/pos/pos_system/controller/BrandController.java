package com.samang.pos.pos_system.controller;

import java.util.List;
import java.util.Map;

import com.samang.pos.pos_system.dto.ModelDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.mapper.ModelMapper;
import com.samang.pos.pos_system.service.ModelService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.samang.pos.pos_system.dto.BrandDTO;
import com.samang.pos.pos_system.mapper.BrandMapper;
import com.samang.pos.pos_system.service.BrandService;


@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequiredArgsConstructor
@RequestMapping("brands")
public class BrandController {
    private final BrandService brandService;
    private final ModelService modelService;
    private final ModelMapper modelMapper;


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
    @Parameters({
        @Parameter(name = "_page",  description = "Page number (default 1)", example = "1"),
        @Parameter(name = "_limit", description = "Page size (default 5)",   example = "5")
    })
    public ResponseEntity<?> getByName(@Parameter(hidden = true) @RequestParam Map<String, String> params) {
        Page<BrandDTO> page = brandService.getBrands(params)
                .map(BrandMapper.INSTANCE::toBrandDTO);
        PageDTO pageDTO = new PageDTO(page);
        return ResponseEntity.ok(pageDTO);
    }

    //search model in brands
    @GetMapping("{id}/models")
    public ResponseEntity<?> getModelByBrand(@PathVariable("id")Integer brandId){
        List<Model> brands = modelService.getByBrand(brandId);
        List<ModelDTO> list = brands.stream()
                .map(modelMapper::toModel)
                .toList();
        return ResponseEntity.ok(list);
    }
}
