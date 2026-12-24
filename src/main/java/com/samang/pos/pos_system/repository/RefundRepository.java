package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Refund;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Report queries leave out voids: a voided sale is already left out of the sales totals. */
public interface RefundRepository extends JpaRepository<Refund, Long> {

    @EntityGraph(attributePaths = {"details", "details.product", "user"})
    List<Refund> findBySaleIdOrderByRefundDateAscIdAsc(Long saleId);

    /** Rows of [productId, sum(unit)] already refunded on a sale. */
    @Query("select d.product.id, sum(d.unit) from RefundDetail d where d.refund.sale.id = :saleId group by d.product.id")
    List<Object[]> refundedUnitsBySale(@Param("saleId") Long saleId);

    /** Older refunds have no cashAmount: they went back the way the sale was paid. */
    @Query("""
            select coalesce(sum(coalesce(r.cashAmount,
                   case when s.paymentMethod = com.samang.pos.pos_system.entity.PaymentMethod.CASH then r.amount else 0 end)), 0)
            from Refund r join r.sale s where r.shift.id = :shiftId""")
    BigDecimal cashRefundedInShift(@Param("shiftId") Long shiftId);

    /** One row of [count, sum(amount), sum(tax)]. */
    @Query("""
            select count(r), coalesce(sum(r.amount), 0), coalesce(sum(r.taxAmount), 0) from Refund r
            where r.refundDate >= :from and r.refundDate < :to and r.kind = com.samang.pos.pos_system.entity.RefundKind.REFUND""")
    List<Object[]> totalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [method, the sale's method, sum(amount), sum(cashAmount)]; method and cashAmount are null on older refunds. */
    @Query("""
            select r.method, s.paymentMethod, sum(r.amount), sum(r.cashAmount) from Refund r join r.sale s
            where r.refundDate >= :from and r.refundDate < :to and r.kind = com.samang.pos.pos_system.entity.RefundKind.REFUND
            group by r.method, s.paymentMethod""")
    List<Object[]> byPaymentMethodBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [refundDate, amount]. */
    @Query("""
            select r.refundDate, r.amount from Refund r
            where r.refundDate >= :from and r.refundDate < :to and r.kind = com.samang.pos.pos_system.entity.RefundKind.REFUND""")
    List<Object[]> datesAndAmountsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [productId, sum(unit)] refunded in [from, to). */
    @Query("""
            select d.product.id, sum(d.unit) from RefundDetail d
            where d.refund.refundDate >= :from and d.refund.refundDate < :to
              and d.refund.kind = com.samang.pos.pos_system.entity.RefundKind.REFUND
            group by d.product.id""")
    List<Object[]> unitsByProductBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
