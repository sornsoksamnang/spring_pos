package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.NewPurchaseOrderDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.dto.PurchaseOrderDTO;
import com.samang.pos.pos_system.dto.ReceivePurchaseDTO;
import com.samang.pos.pos_system.dto.SupplierDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.serviceImpl.PurchaseService;
import com.samang.pos.pos_system.util.Pagination;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin only (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
public class PurchaseController {
    private final PurchaseService service;
    private final CurrentUser currentUser;

    @GetMapping("suppliers")
    public List<SupplierDTO> suppliers() {
        return service.suppliers();
    }

    @PostMapping("suppliers")
    public ResponseEntity<SupplierDTO> createSupplier(@Valid @RequestBody SupplierDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.saveSupplier(null, dto));
    }

    @PutMapping("suppliers/{id}")
    public SupplierDTO updateSupplier(@PathVariable("id") Long id, @Valid @RequestBody SupplierDTO dto) {
        return service.saveSupplier(id, dto);
    }

    @GetMapping("purchase-orders")
    public PageDTO list(@RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
                        @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "20") int limit) {
        return new PageDTO(service.list(Pagination.getPageable(page, Math.min(limit, 100))));
    }

    @GetMapping("purchase-orders/{id}")
    public PurchaseOrderDTO get(@PathVariable("id") Long id) {
        return service.get(id);
    }

    @PostMapping("purchase-orders")
    public ResponseEntity<PurchaseOrderDTO> create(@Valid @RequestBody NewPurchaseOrderDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto, currentUser.get()));
    }

    /** The goods go into the stock of your own branch. */
    @PostMapping("purchase-orders/{id}/receive")
    public PurchaseOrderDTO receive(@PathVariable("id") Long id, @Valid @RequestBody ReceivePurchaseDTO dto) {
        return service.receive(id, dto, currentUser.get());
    }

    @PostMapping("purchase-orders/{id}/cancel")
    public PurchaseOrderDTO cancel(@PathVariable("id") Long id) {
        return service.cancel(id);
    }
}
