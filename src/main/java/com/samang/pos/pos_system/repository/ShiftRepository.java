package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Shift;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShiftRepository extends JpaRepository<Shift, Long> {
    @EntityGraph(attributePaths = {"cashier"})
    Optional<Shift> findFirstByCashierIdAndClosedAtIsNull(Long cashierId);

    @EntityGraph(attributePaths = {"cashier"})
    Optional<Shift> findWithCashierById(Long id);

    @EntityGraph(attributePaths = {"cashier"})
    Page<Shift> findAllByOrderByOpenedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"cashier"})
    Page<Shift> findByCashierIdOrderByOpenedAtDesc(Long cashierId, Pageable pageable);
}
