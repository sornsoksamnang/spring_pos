package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.dto.SerialUnitDTO;
import com.samang.pos.pos_system.dto.SerialsDTO;
import com.samang.pos.pos_system.dto.TrackingDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.serviceImpl.SerialService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SerialController {
    private final SerialService service;
    private final CurrentUser currentUser;

    /** Who bought this phone, when, and is it under warranty? */
    @GetMapping("serials/{number}")
    public SerialUnitDTO find(@PathVariable("number") String number) {
        return service.find(number);
    }

    @GetMapping("products/{productId}/serials")
    public List<SerialUnitDTO> inStock(@PathVariable("productId") Long productId) {
        return service.inStock(productId, currentUser.get());
    }

    /** Admin only: numbers of units already in stock. */
    @PostMapping("products/{productId}/serials")
    public ResponseEntity<Void> add(@PathVariable("productId") Long productId, @Valid @RequestBody SerialsDTO dto) {
        service.add(productId, dto.serials(), currentUser.get());
        return ResponseEntity.noContent().build();
    }

    /** Admin only. */
    @PutMapping("products/{productId}/tracking")
    public ProductListDTO setTracking(@PathVariable("productId") Long productId, @Valid @RequestBody TrackingDTO dto) {
        return service.setTracking(productId, dto);
    }
}
