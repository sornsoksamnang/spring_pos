package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.dto.ReasonDTO;
import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.RefundService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.util.DateRange;
import com.samang.pos.pos_system.util.Pagination;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("sales")
public class SaleController {
    private final SaleService saleService;
    private final RefundService refundService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<SaleResponseDTO> sell(@Valid @RequestBody SaleDTO saleDTO) {
        return ResponseEntity.status(HttpStatus.CREATED).body(saleService.sell(saleDTO, currentUser.get()));
    }

    /** Sales history, newest first. Dates are yyyy-MM-dd, both included, default today. */
    @GetMapping
    @Parameters({
            @Parameter(name = "_page", description = "Page number (default 1)", example = "1"),
            @Parameter(name = "_limit", description = "Page size (default 10)", example = "10")
    })
    public ResponseEntity<PageDTO> list(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "cashierId", required = false) Long cashierId,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @Parameter(hidden = true) @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "10") int limit) {
        Pageable pageable = Pagination.getPageable(page, Math.min(limit, 100));
        return ResponseEntity.ok(new PageDTO(
                saleService.list(DateRange.of(from, to), cashierId, currentUser.get(), pageable)));
    }

    /** Admin only: give back some units; they return to stock. */
    @PostMapping("{saleId}/refunds")
    public ResponseEntity<SaleResponseDTO> refund(@PathVariable("saleId") Long saleId, @Valid @RequestBody RefundRequestDTO request) {
        return ResponseEntity.ok(refundService.refund(saleId, request, currentUser.get()));
    }

    /** Admin only: cancel a sale that was a mistake. */
    @PostMapping("{saleId}/void")
    public ResponseEntity<SaleResponseDTO> voidSale(@PathVariable("saleId") Long saleId, @Valid @RequestBody ReasonDTO request) {
        return ResponseEntity.ok(refundService.voidSale(saleId, request.reason(), currentUser.get()));
    }

    @GetMapping("{saleId}")
    public ResponseEntity<SaleResponseDTO> getById(@PathVariable("saleId") Long saleId) {
        return ResponseEntity.ok(saleService.getById(saleId, currentUser.get()));
    }
}
