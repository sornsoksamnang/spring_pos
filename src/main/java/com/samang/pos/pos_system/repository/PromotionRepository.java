package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Promotion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {
    @EntityGraph(attributePaths = {"brand", "product"})
    @Query("select p from Promotion p where p.active = true and p.startsOn <= :day and p.endsOn >= :day")
    List<Promotion> runningOn(@Param("day") LocalDate day);

    @EntityGraph(attributePaths = {"brand", "product"})
    List<Promotion> findAllByOrderByEndsOnDescIdDesc();
}
