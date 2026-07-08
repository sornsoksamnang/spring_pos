package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModelRepository extends JpaRepository<Model,Integer> {
    List<Model> findByBrandId(Integer brandId);
}
