package com.samang.pos.pos_system.util;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.dto.BrandDTO;


public class Mapper {
    public static Brand toBrand(BrandDTO dto) {
        Brand brand = new Brand();
        //brand.setId(dto.getId());
        brand.setName(dto.getName());
        return brand;
    }

    public static BrandDTO toBrandDTO(Brand brand) {
        BrandDTO dto = new BrandDTO();
        //dto.setId(brand.getId());
        dto.setName(brand.getName());
        return dto;
    }
}