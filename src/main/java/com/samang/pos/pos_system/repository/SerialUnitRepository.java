package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.SerialStatus;
import com.samang.pos.pos_system.entity.SerialUnit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SerialUnitRepository extends JpaRepository<SerialUnit, Long> {
    @EntityGraph(attributePaths = {"product", "branch", "sale", "sale.customer"})
    Optional<SerialUnit> findBySerialNumber(String serialNumber);

    List<SerialUnit> findBySaleIdAndProductIdAndStatus(Long saleId, Long productId, SerialStatus status);

    @EntityGraph(attributePaths = {"branch"})
    List<SerialUnit> findByProductIdAndStatusOrderByIdAsc(Long productId, SerialStatus status);

    long countByProductIdAndStatusAndBranchId(Long productId, SerialStatus status, Long branchId);
}
