package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.SalePayment;
import com.samang.pos.pos_system.entity.SaleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface SalePaymentRepository extends JpaRepository<SalePayment, Long> {
    /** Rows of [method, sum(amount)] for sales in [from, to), voids left out. */
    @Query("""
            select p.method, sum(p.amount) from SalePayment p
            where p.sale.saleDate >= :from and p.sale.saleDate < :to
              and (p.sale.status is null or p.sale.status <> com.samang.pos.pos_system.entity.SaleStatus.VOIDED)
            group by p.method""")
    List<Object[]> byMethodBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select coalesce(sum(p.amount), 0) from SalePayment p
            where p.sale.shift.id = :shiftId and p.method = com.samang.pos.pos_system.entity.PaymentMethod.CASH""")
    BigDecimal cashInShift(@Param("shiftId") Long shiftId);
}
