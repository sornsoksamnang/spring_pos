package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.BranchDTO;
import com.samang.pos.pos_system.dto.BranchUnitsDTO;
import com.samang.pos.pos_system.dto.StockCountDTO;
import com.samang.pos.pos_system.dto.StockCountResultDTO;
import com.samang.pos.pos_system.dto.TransferDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.serviceImpl.BranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Everyone can see branches; admins change them and move stock (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("branches")
public class BranchController {
    private final BranchService service;
    private final CurrentUser currentUser;

    @GetMapping
    public List<BranchDTO> list() {
        return service.list();
    }

    @PostMapping
    public ResponseEntity<BranchDTO> create(@Valid @RequestBody BranchDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(null, dto));
    }

    @PutMapping("{id}")
    public BranchDTO update(@PathVariable("id") Long id, @Valid @RequestBody BranchDTO dto) {
        return service.save(id, dto);
    }

    @GetMapping("stock/{productId}")
    public List<BranchUnitsDTO> unitsOf(@PathVariable("productId") Long productId) {
        return service.unitsOf(productId);
    }

    @PostMapping("transfers")
    public ResponseEntity<Void> transfer(@Valid @RequestBody TransferDTO dto) {
        service.transfer(dto, currentUser.get());
        return ResponseEntity.noContent().build();
    }

    /** Count stock in your own branch. */
    @PostMapping("stock-count")
    public List<StockCountResultDTO> count(@Valid @RequestBody StockCountDTO dto) {
        return service.count(dto, currentUser.get());
    }
}
