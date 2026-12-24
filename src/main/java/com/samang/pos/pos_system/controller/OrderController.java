package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.shop.OrderRefundRequestDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.shop.CompleteOrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderStatusDTO;
import com.samang.pos.pos_system.entity.OrderStatus;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.OrderService;
import com.samang.pos.pos_system.util.Pagination;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Online orders from the shop, for all staff: confirm, mark ready, cancel, and ring up at collection. */
@RestController
@RequiredArgsConstructor
@RequestMapping("orders")
public class OrderController {
    private final OrderService orderService;
    private final KhqrService khqrService;
    private final CurrentUser currentUser;

    /** status is a comma-separated list, e.g. PENDING,CONFIRMED,READY; empty means all. */
    @GetMapping
    public ResponseEntity<PageDTO> list(
            @RequestParam(name = "status", required = false) List<OrderStatus> status,
            @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "20") int limit) {
        return ResponseEntity.ok(new PageDTO(orderService.list(status, Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    @GetMapping("counts")
    public ResponseEntity<Map<OrderStatus, Long>> counts() {
        return ResponseEntity.ok(orderService.counts());
    }

    @GetMapping("{orderId}")
    public ResponseEntity<OrderDTO> get(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(orderService.get(orderId));
    }

    @PostMapping("{orderId}/status")
    public ResponseEntity<OrderDTO> setStatus(@PathVariable("orderId") Long orderId, @Valid @RequestBody OrderStatusDTO change) {
        return ResponseEntity.ok(orderService.setStatus(orderId, change));
    }

    /** Ask Bakong now whether the customer paid the order's KHQR ("Verify payment", as in CEC-Electronic). */
    @PostMapping("{orderId}/verify-payment")
    public ResponseEntity<KhqrService.VerifyResult> verifyPayment(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(khqrService.verifyOrderPayment(orderId));
    }

    /** Admin only: record that a cancelled order's payment was given back. */
    @PostMapping("{orderId}/refund")
    public ResponseEntity<OrderDTO> refund(@PathVariable("orderId") Long orderId, @Valid @RequestBody OrderRefundRequestDTO request) {
        return ResponseEntity.ok(orderService.refund(orderId, request, currentUser.get()));
    }

    @PostMapping("{orderId}/complete")
    public ResponseEntity<SaleResponseDTO> complete(@PathVariable("orderId") Long orderId,
                                                    @Valid @RequestBody CompleteOrderDTO payment) {
        return ResponseEntity.ok(orderService.complete(orderId, payment, currentUser.get()));
    }
}
