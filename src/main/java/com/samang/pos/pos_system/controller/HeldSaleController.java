package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.HeldSaleDTO;
import com.samang.pos.pos_system.dto.HoldSaleDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.serviceImpl.HeldSaleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("held-sales")
public class HeldSaleController {
    private final HeldSaleService service;
    private final CurrentUser currentUser;

    @GetMapping
    public List<HeldSaleDTO> list() {
        return service.list(currentUser.get());
    }

    @PostMapping
    public ResponseEntity<HeldSaleDTO> hold(@Valid @RequestBody HoldSaleDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.hold(dto, currentUser.get()));
    }

    /** Returns the sale with its cart and takes it off the list. */
    @PostMapping("{id}/resume")
    public HeldSaleDTO resume(@PathVariable("id") Long id) {
        return service.resume(id, currentUser.get());
    }

    @PostMapping("{id}/discard")
    public ResponseEntity<Void> discard(@PathVariable("id") Long id) {
        service.discard(id, currentUser.get());
        return ResponseEntity.noContent().build();
    }
}
