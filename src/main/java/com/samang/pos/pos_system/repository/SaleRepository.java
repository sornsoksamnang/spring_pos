package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import com.samang.pos.pos_system.entity.Sale;

import java.util.List;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long>{

}