package com.samang.pos.pos_system.serviceImpl;

import java.util.List;
import java.util.Map;

import com.samang.pos.pos_system.spec.BrandFilter;
import com.samang.pos.pos_system.spec.BrandSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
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

    @Override
    public Brand getBrandById(Integer id) {
        return brandRepository.findById(id)
            //.orElseThrow(() -> new HttpClientErrorException(HttpStatus.NOT_FOUND, "Brand not found with id: " + id));
            .orElseThrow(() -> new ResponeNotFoundException("Brand", id));
    }

    @Override
    public Brand updateBrand (Integer id , Brand brandUpdate){
        Brand brand = getBrandById(id);
        brand.setName(brandUpdate.getName());
        return brandRepository.save(brand);
    }
    @Override
    public List<Brand> getBrands(Map<String, String> params) {
        BrandFilter brandFilter = new BrandFilter();
        if (params.containsKey("name")) {
            brandFilter.setName(params.get("name"));
        }
        if (params.containsKey("id")) {
            brandFilter.setId(Integer.parseInt(params.get("id")));
        }
        return brandRepository.findAll(new BrandSpec(brandFilter));
    }
}

