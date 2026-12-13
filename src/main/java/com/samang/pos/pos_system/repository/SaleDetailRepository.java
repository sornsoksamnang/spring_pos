package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import com.samang.pos.pos_system.entity.SaleDetail;

import java.util.List;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long>{

}