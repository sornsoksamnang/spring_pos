package com.samang.pos.pos_system.service;

import java.util.Map;

import org.springframework.data.domain.Page;

import com.samang.pos.pos_system.entity.Brand;

public interface BrandService {
    Brand createBrand(Brand brand);
    Brand getBrandById(Integer id);
    Brand updateBrand(Integer id, Brand brandUpdate);
    Page<Brand> getBrands(Map<String, String> params);
}
