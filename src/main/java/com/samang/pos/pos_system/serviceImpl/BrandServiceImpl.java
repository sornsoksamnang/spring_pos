package com.samang.pos.pos_system.serviceImpl;

import java.util.Map;

import com.samang.pos.pos_system.spec.BrandFilter;
import com.samang.pos.pos_system.spec.BrandSpec;
import com.samang.pos.pos_system.util.Pagination;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.service.BrandService;

@Service
@RequiredArgsConstructor
public class BrandServiceImpl implements BrandService {

    @Autowired
    private final BrandRepository brandRepository;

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
    public Page<Brand> getBrands(Map<String, String> params) {
        BrandFilter brandFilter = new BrandFilter();
        if (params.containsKey("name")) {
            brandFilter.setName(params.get("name"));
        }
        if (params.containsKey("id")) {
            brandFilter.setId(Integer.parseInt(params.get("id")));
        }
        BrandSpec brandSpec = new BrandSpec(brandFilter);

        int pageNumber = params.containsKey(Pagination.PAGE_NUMBER)
                ? Integer.parseInt(params.get(Pagination.PAGE_NUMBER))
                : Pagination.DEFAULT_PAGE_NUMBER;
        int pageLimit = params.containsKey(Pagination.PAGE_LIMIT)
                ? Integer.parseInt(params.get(Pagination.PAGE_LIMIT))
                : Pagination.DEFAULT_PAGE_LIMIT;

        Pageable pageable = Pagination.getPageable(pageNumber, pageLimit);
        return brandRepository.findAll(brandSpec, pageable);
    }
}

