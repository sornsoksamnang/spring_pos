package com.samang.pos.pos_system.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import com.samang.pos.pos_system.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long>, JpaSpecificationExecutor<Sale> {

    @EntityGraph(attributePaths = {"details", "details.product", "cashier", "customer"})
    Optional<Sale> findWithDetailsById(Long id);

    /** Locks the sale until the transaction ends, so two refunds can't both give back the same units. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = {"cashier", "customer"})
    Page<Sale> findAll(Specification<Sale> spec, Pageable pageable);

    /** One row of [count, sum(subtotal), sum(discount), sum(total), sum(tax)] for sales in [from, to), voids left out. */
    @Query("""
            select count(s), coalesce(sum(s.subtotal), 0), coalesce(sum(s.discountAmount), 0) + coalesce(sum(s.pointsDiscount), 0), coalesce(sum(s.totalAmount), 0),
                   coalesce(sum(s.taxAmount), 0)
            from Sale s where s.saleDate >= :from and s.saleDate < :to and (s.status is null or s.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)""")
    List<Object[]> totalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [paymentMethod, sum(total)] for sales from before payments were kept in parts; see SalePaymentRepository. */
    @Query("""
            select s.paymentMethod, coalesce(sum(s.totalAmount), 0)
            from Sale s where s.saleDate >= :from and s.saleDate < :to and (s.status is null or s.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)
              and not exists (select 1 from SalePayment p where p.sale = s)
            group by s.paymentMethod""")
    List<Object[]> revenueByPaymentMethod(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [saleDate, total]; grouped by day in Java so it works the same on every database. */
    @Query("select s.saleDate, s.totalAmount from Sale s where s.saleDate >= :from and s.saleDate < :to and (s.status is null or s.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)")
    List<Object[]> datesAndTotalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Override
    @EntityGraph(attributePaths = {"cashier", "customer"})
    List<Sale> findAll(Specification<Sale> spec, Sort sort);

    /** One row of [count, sum(total), sum(total of cash sales without payment parts)] for a shift. */
    @Query("""
            select count(s), coalesce(sum(s.totalAmount), 0),
                   coalesce(sum(case when s.paymentMethod = com.samang.pos.pos_system.entity.PaymentMethod.CASH
                                      and not exists (select 1 from SalePayment p where p.sale = s) then s.totalAmount else 0 end), 0)
            from Sale s where s.shift.id = :shiftId""")
    List<Object[]> shiftTotals(@Param("shiftId") Long shiftId);

    /** Rows of [customerId, visits, spent after refunds, last visit], voids left out. */
    @Query("""
            select s.customer.id, count(s), coalesce(sum(s.totalAmount - coalesce(s.refundedAmount, 0)), 0), max(s.saleDate)
            from Sale s where s.customer.id in :customerIds and (s.status is null or s.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)
            group by s.customer.id""")
    List<Object[]> customerStats(@Param("customerIds") Collection<Long> customerIds);

    Optional<Sale> findByClientId(String clientId);

    /** Rows of [branch name, cashier name, count, sum(total)], voids left out. */
    @Query("""
            select b.name, coalesce(c.fullName, c.username), count(s), coalesce(sum(s.totalAmount), 0)
            from Sale s left join s.branch b left join s.cashier c
            where s.saleDate >= :from and s.saleDate < :to and (s.status is null or s.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)
            group by b.name, c.id, c.fullName, c.username""")
    List<Object[]> byBranchAndCashier(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
