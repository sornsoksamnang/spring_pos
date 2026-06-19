package com.samang.pos.pos_system.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.samang.pos.pos_system.entity.Brand;


@Repository
public interface BrandRepository extends JpaRepository<Brand, Integer> {
    
}
