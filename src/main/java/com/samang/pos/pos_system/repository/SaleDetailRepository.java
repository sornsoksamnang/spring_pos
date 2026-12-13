package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.SaleDetail;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long> {

    /** Rows of [saleId, sum(unit)]. */
    @Query("select d.sale.id, sum(d.unit) from SaleDetail d where d.sale.id in :saleIds group by d.sale.id")
    List<Object[]> unitCountsBySale(@Param("saleIds") Collection<Long> saleIds);

    /** Rows of [productId, sum(unit)] for sales in [from, to). */
    @Query("""
            select d.product.id, sum(d.unit) from SaleDetail d
            where d.sale.saleDate >= :from and d.sale.saleDate < :to
            group by d.product.id""")
    List<Object[]> unitsByProductBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [productId, productName, sum(unit), sum(amount)], best sellers first. */
    @Query("""
            select d.product.id, d.product.name, sum(d.unit), sum(d.amount) from SaleDetail d
            where d.sale.saleDate >= :from and d.sale.saleDate < :to
            group by d.product.id, d.product.name
            order by sum(d.unit) desc, sum(d.amount) desc""")
    List<Object[]> topProductsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, Pageable limit);
}
