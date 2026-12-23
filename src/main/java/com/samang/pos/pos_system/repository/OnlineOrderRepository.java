package com.samang.pos.pos_system.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import com.samang.pos.pos_system.entity.OnlineOrder;
import com.samang.pos.pos_system.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OnlineOrderRepository extends JpaRepository<OnlineOrder, Long> {
    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<OnlineOrder> findByCode(String code);

    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<OnlineOrder> findWithItemsById(Long id);

    /** Locks the order until the transaction ends, so it can't be rung up twice or cancelled while it is rung up. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OnlineOrder o where o.id = :id")
    Optional<OnlineOrder> findByIdForUpdate(Long id);

    Page<OnlineOrder> findByStatusInOrderByCreatedAtDesc(Collection<OrderStatus> statuses, Pageable pageable);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"items", "items.product"})
    List<OnlineOrder> findTop50ByAccountIdOrderByCreatedAtDesc(Long accountId);

    long countByPhoneAndStatusIn(String phone, Collection<OrderStatus> statuses);

    /** Rows of [status, count]. */
    @Query("select o.status, count(o) from OnlineOrder o group by o.status")
    List<Object[]> countByStatus();

    /** Rows of [orderId, number of units]. */
    @Query("select i.order.id, sum(i.quantity) from OnlineOrderItem i where i.order.id in :ids group by i.order.id")
    List<Object[]> unitCounts(Collection<Long> ids);

    /** Rows of [orderId, sum(quantity * unitPrice)]. */
    @Query("select i.order.id, sum(i.quantity * i.unitPrice) from OnlineOrderItem i where i.order.id in :ids group by i.order.id")
    List<Object[]> subtotals(Collection<Long> ids);
}
