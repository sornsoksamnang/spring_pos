package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.ProductImportHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductImportHistoryRepository extends JpaRepository<ProductImportHistory, Long> {

    /** Rows of [productId, sum(units * price), sum(units)] over imports that have a price. */
    @Query("""
            select h.product.id, sum(h.importUnit * h.pricePerUnit), sum(h.importUnit)
            from ProductImportHistory h
            where h.product.id in :productIds and h.pricePerUnit is not null and h.importUnit > 0
            group by h.product.id""")
    List<Object[]> importCostsByProduct(@Param("productIds") Collection<Long> productIds);
}
