package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.BranchStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BranchStockRepository extends JpaRepository<BranchStock, Long> {
    Optional<BranchStock> findByBranchIdAndProductId(Long branchId, Long productId);

    /** Units of a product outside the main branch. */
    @Query("select coalesce(sum(s.units), 0) from BranchStock s where s.product.id = :productId")
    long unitsOutsideMain(@Param("productId") Long productId);

    @Query("select s.product.id, s.units from BranchStock s where s.branch.id = :branchId and s.product.id in :productIds")
    List<Object[]> unitsInBranch(@Param("branchId") Long branchId, @Param("productIds") Collection<Long> productIds);

    @Query("select s.product.id, sum(s.units) from BranchStock s where s.product.id in :productIds group by s.product.id")
    List<Object[]> unitsOutsideMain(@Param("productIds") Collection<Long> productIds);
}
