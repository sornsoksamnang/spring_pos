package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.KhqrStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface KhqrPaymentRepository extends JpaRepository<KhqrPayment, Long> {
    /** The newest QR made for an order: the one the shopper is looking at. */
    Optional<KhqrPayment> findFirstByOrderIdOrderByCreatedAtDescIdDesc(Long orderId);

    Optional<KhqrPayment> findFirstByOrderIdAndStatus(Long orderId, KhqrStatus status);

    /** Locked, so two tills can't ring up two sales on one payment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from KhqrPayment p where p.id = :id")
    Optional<KhqrPayment> findByIdForUpdate(Long id);

    /** Shop payments still waiting, newest first: a shopper waiting now matters more than an old abandoned order. */
    @Query("select p from KhqrPayment p where p.status = com.samang.pos.pos_system.entity.KhqrStatus.PENDING"
            + " and p.order is not null and p.createdAt >= :since order by p.createdAt desc")
    List<KhqrPayment> pendingOrderPayments(LocalDateTime since, Pageable pageable);
}
