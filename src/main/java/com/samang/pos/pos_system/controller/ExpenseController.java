package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ExpenseDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.serviceImpl.ExpenseService;
import com.samang.pos.pos_system.util.DateRange;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Admin only (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("expenses")
public class ExpenseController {
    private final ExpenseService service;
    private final CurrentUser currentUser;

    @GetMapping
    public List<ExpenseDTO> list(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(DateRange.of(from, to));
    }

    @PostMapping
    public ResponseEntity<ExpenseDTO> add(@Valid @RequestBody ExpenseDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.add(dto, currentUser.get()));
    }

    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
