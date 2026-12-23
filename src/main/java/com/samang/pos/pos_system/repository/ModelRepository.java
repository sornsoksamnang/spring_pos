package com.samang.pos.pos_system.repository;

import java.util.Optional;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModelRepository extends JpaRepository<Model,Long> {
    List<Model> findByBrandId(Long brandId);

    Optional<Model> findFirstByBrandIdAndNameIgnoreCase(Long brandId, String name);
}
