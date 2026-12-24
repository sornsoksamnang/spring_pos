package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.CashMovement;
import com.samang.pos.pos_system.entity.CashMovementType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CashMovementRepository extends JpaRepository<CashMovement, Long> {
    @EntityGraph(attributePaths = {"user"})
    List<CashMovement> findByShiftIdOrderByCreatedAtAscIdAsc(Long shiftId);

    @Query("select coalesce(sum(c.amount), 0) from CashMovement c where c.shift.id = :shiftId and c.type = :type")
    BigDecimal totalInShift(@Param("shiftId") Long shiftId, @Param("type") CashMovementType type);
}
