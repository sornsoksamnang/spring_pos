package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.ProductImportHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface ProductImportHistoryRepository extends JpaRepository<ProductImportHistory, Long> {

}