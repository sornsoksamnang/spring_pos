package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long>, JpaSpecificationExecutor<Sale> {

    @EntityGraph(attributePaths = {"details", "details.product", "cashier"})
    Optional<Sale> findWithDetailsById(Long id);

    @Override
    @EntityGraph(attributePaths = {"cashier"})
    Page<Sale> findAll(Specification<Sale> spec, Pageable pageable);

    /** Rows of [count, sum(subtotal), sum(discount), sum(total)] for sales in [from, to). */
    @Query("""
            select count(s), coalesce(sum(s.subtotal), 0), coalesce(sum(s.discountAmount), 0), coalesce(sum(s.totalAmount), 0)
            from Sale s where s.saleDate >= :from and s.saleDate < :to""")
    List<Object[]> totalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [paymentMethod, sum(total)]. */
    @Query("""
            select s.paymentMethod, coalesce(sum(s.totalAmount), 0)
            from Sale s where s.saleDate >= :from and s.saleDate < :to
            group by s.paymentMethod""")
    List<Object[]> revenueByPaymentMethod(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [saleDate, total]; grouped by day in Java so it works the same on every database. */
    @Query("select s.saleDate, s.totalAmount from Sale s where s.saleDate >= :from and s.saleDate < :to")
    List<Object[]> datesAndTotalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
