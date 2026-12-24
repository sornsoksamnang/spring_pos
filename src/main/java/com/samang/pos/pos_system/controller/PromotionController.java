package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.PromotionDTO;
import com.samang.pos.pos_system.serviceImpl.PromotionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin only (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("promotions")
public class PromotionController {
    private final PromotionService service;

    @GetMapping
    public List<PromotionDTO> list() {
        return service.list();
    }

    @PostMapping
    public ResponseEntity<PromotionDTO> create(@Valid @RequestBody PromotionDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(null, dto));
    }

    @PutMapping("{id}")
    public PromotionDTO update(@PathVariable("id") Long id, @Valid @RequestBody PromotionDTO dto) {
        return service.save(id, dto);
    }
}
