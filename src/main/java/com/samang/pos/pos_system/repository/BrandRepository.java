package com.samang.pos.pos_system.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.samang.pos.pos_system.entity.Brand;


@Repository
public interface BrandRepository extends JpaRepository<Brand, Long> , JpaSpecificationExecutor<Brand> {
    List <Brand> findByNameLike(String name);
    List <Brand> findByNameContaining (String name);

    Optional<Brand> findFirstByNameIgnoreCase(String name);
}
