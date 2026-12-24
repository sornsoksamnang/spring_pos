package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.HeldSale;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HeldSaleRepository extends JpaRepository<HeldSale, Long> {
    @EntityGraph(attributePaths = {"user"})
    List<HeldSale> findByBranchIdOrderByIdDesc(Long branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HeldSale h where h.id = :id")
    Optional<HeldSale> findByIdForUpdate(@Param("id") Long id);
}
