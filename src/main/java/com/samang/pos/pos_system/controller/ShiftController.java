package com.samang.pos.pos_system.controller;

import java.util.List;
import com.samang.pos.pos_system.dto.CashMovementDTO;
import com.samang.pos.pos_system.dto.CashMovementRequestDTO;
import com.samang.pos.pos_system.dto.CloseShiftDTO;
import com.samang.pos.pos_system.dto.OpenShiftDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.dto.ShiftDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.ShiftService;
import com.samang.pos.pos_system.util.Pagination;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Opening and counting the cash drawer. Each user has at most one open shift. */
@RestController
@RequiredArgsConstructor
@RequestMapping("shifts")
public class ShiftController {
    private final ShiftService shiftService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<ShiftDTO> open(@Valid @RequestBody OpenShiftDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(shiftService.open(dto, currentUser.get()));
    }

    /** The signed-in user's open shift, or 204 No Content when there is none. */
    @GetMapping("current")
    public ResponseEntity<ShiftDTO> current() {
        return shiftService.current(currentUser.get())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("current/close")
    public ResponseEntity<ShiftDTO> close(@Valid @RequestBody CloseShiftDTO dto) {
        return ResponseEntity.ok(shiftService.close(dto, currentUser.get()));
    }

    /** Admin only: close a shift someone else left open. */
    @PostMapping("{shiftId}/close")
    public ResponseEntity<ShiftDTO> closeById(@PathVariable("shiftId") Long shiftId, @Valid @RequestBody CloseShiftDTO dto) {
        return ResponseEntity.ok(shiftService.closeById(shiftId, dto));
    }

    @GetMapping
    public ResponseEntity<PageDTO> list(
            @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "20") int limit) {
        return ResponseEntity.ok(new PageDTO(shiftService.list(currentUser.get(), Pagination.getPageable(page, Math.min(limit, 100)))));
    }

    /** Put cash in or take it out of your own open drawer. */
    @PostMapping("current/cash")
    public ResponseEntity<ShiftDTO> moveCash(@Valid @RequestBody CashMovementRequestDTO dto) {
        return ResponseEntity.ok(shiftService.moveCash(dto, currentUser.get()));
    }

    @GetMapping("{shiftId}/cash")
    public ResponseEntity<List<CashMovementDTO>> cashMovements(@PathVariable("shiftId") Long shiftId) {
        return ResponseEntity.ok(shiftService.cashMovements(shiftId, currentUser.get()));
    }

    @GetMapping("{shiftId}")
    public ResponseEntity<ShiftDTO> get(@PathVariable("shiftId") Long shiftId) {
        return ResponseEntity.ok(shiftService.get(shiftId, currentUser.get()));
    }
}
