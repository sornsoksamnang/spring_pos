package com.samang.pos.pos_system.service;
import java.util.List;
import java.util.Map;

import com.samang.pos.pos_system.entity.Brand;

public interface BrandService {
    Brand createBrand(Brand brand);
    Brand getBrandById(Integer id);
    Brand updateBrand(Integer id, Brand brandUpdate);
    List<Brand> getBrands(Map<String, String> params);
}
