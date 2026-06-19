package com.samang.pos.pos_system.serviceImpl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.service.BrandService;

@Service
public class BrandServiceImpl implements BrandService {

    @Autowired
    private BrandRepository brandRepository;

    @Override
    public Brand createBrand(Brand brand) {
        return brandRepository.save(brand);
    }
}
