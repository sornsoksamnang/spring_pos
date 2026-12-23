package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.CustomerDTO;
import com.samang.pos.pos_system.dto.CustomerRequestDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.CustomerService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.util.Pagination;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Cashiers can look customers up and add them at the till; editing is for admins (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("customers")
public class CustomerController {
    private final CustomerService customerService;
    private final SaleService saleService;
    private final CurrentUser currentUser;

    @GetMapping
    public ResponseEntity<PageDTO> search(
            @RequestParam(name = "q", required = false) String q,
            @Parameter(description = "Page number (default 1)") @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @Parameter(description = "Page size (default 20)") @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "20") int limit) {
        return ResponseEntity.ok(new PageDTO(customerService.search(q, Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    @GetMapping("{customerId}")
    public ResponseEntity<CustomerDTO> get(@PathVariable("customerId") Long customerId) {
        return ResponseEntity.ok(customerService.get(customerId));
    }

    @GetMapping("{customerId}/sales")
    public ResponseEntity<PageDTO> sales(
            @PathVariable("customerId") Long customerId,
            @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "10") int limit) {
        customerService.get(customerId);
        return ResponseEntity.ok(new PageDTO(saleService.listForCustomer(customerId, currentUser.get(),
                Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    @PostMapping
    public ResponseEntity<CustomerDTO> create(@Valid @RequestBody CustomerRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(dto));
    }

    @PutMapping("{customerId}")
    public ResponseEntity<CustomerDTO> update(@PathVariable("customerId") Long customerId,
                                              @Valid @RequestBody CustomerRequestDTO dto) {
        return ResponseEntity.ok(customerService.update(customerId, dto));
    }
}
