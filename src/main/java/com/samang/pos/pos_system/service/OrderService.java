package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.shop.OrderRefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.shop.CompleteOrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderStatusDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface OrderService {
    /** Public: checks stock and price, links or creates the customer by phone. */
    ShopOrderDTO place(ShopOrderRequestDTO request);

    /** As {@link #place(ShopOrderRequestDTO)}, remembered on the shopper's account when {@code accountId} is given. */
    ShopOrderDTO place(ShopOrderRequestDTO request, Long accountId);

    /** A shopper's own orders, newest first. */
    List<ShopOrderDTO> ordersOf(Long accountId);

    /** Public: the order behind a tracking code. */
    ShopOrderDTO track(String code);

    /** Staff: newest first. */
    Page<OrderDTO> list(Collection<OrderStatus> statuses, Pageable pageable);

    OrderDTO get(Long orderId);

    Map<OrderStatus, Long> counts();

    /** Confirm, mark ready or cancel. Completing goes through {@link #complete}. */
    OrderDTO setStatus(Long orderId, OrderStatusDTO change);

    /** Records that a cancelled order's KHQR payment was given back; cash comes out of the user's open drawer. */
    OrderDTO refund(Long orderId, OrderRefundRequestDTO request, AppUser user);

    /** Rings the order up as a sale by this user and closes it; returns the receipt. */
    SaleResponseDTO complete(Long orderId, CompleteOrderDTO payment, AppUser user);
}
