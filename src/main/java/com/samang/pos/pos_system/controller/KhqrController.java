package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.dto.KhqrRequestDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.KhqrService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * KHQR at the register, for all staff: show a QR for the sale's total, wait until Bakong confirms it,
 * then ring the sale up with {@code paymentMethod: QR} and {@code khqrPaymentId}.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("payments/khqr")
public class KhqrController {
    private final KhqrService khqrService;
    private final CurrentUser currentUser;

    /** Whether the register can take KHQR. */
    @GetMapping
    public ResponseEntity<Map<String, Boolean>> status() {
        // The register only finishes a KHQR sale once Bakong confirms it, so it needs a working token.
        return ResponseEntity.ok(Map.of("enabled", khqrService.enabled() && khqrService.confirms()));
    }

    @PostMapping
    public ResponseEntity<KhqrDTO> create(@Valid @RequestBody KhqrRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(khqrService.forRegister(request.amount(), currentUser.get()));
    }

    /** Poll this every few seconds; Bakong itself is asked at most once per pos.bakong.check-every. */
    @GetMapping("{paymentId}")
    public ResponseEntity<KhqrDTO> get(@PathVariable("paymentId") Long paymentId) {
        return ResponseEntity.ok(khqrService.registerPayment(paymentId));
    }
}
