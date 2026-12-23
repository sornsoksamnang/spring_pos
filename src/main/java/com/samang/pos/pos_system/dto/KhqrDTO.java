package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.KhqrStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * A KHQR to show, and whether it has been paid.
 *
 * @param qr               the text to draw as a QR code
 * @param secondsLeft      until the banking app refuses it; 0 once expired. Counted on the server, so a
 *                         page whose clock is off still counts down right.
 */
public record KhqrDTO(Long id, String qr, BigDecimal amount, String currency, String merchantName, String billNumber,
                      KhqrStatus status, LocalDateTime createdAt, LocalDateTime expiresAt, long secondsLeft,
                      LocalDateTime paidAt) {

    public static KhqrDTO from(KhqrPayment p, LocalDateTime now) {
        long left = p.getStatus() == KhqrStatus.PENDING ? Math.max(0, Duration.between(now, p.getExpiresAt()).toSeconds()) : 0;
        return new KhqrDTO(p.getId(), p.getQrString(), p.getAmount(), p.getCurrency(), p.getMerchantName(),
                p.getBillNumber(), p.getStatus(), p.getCreatedAt(), p.getExpiresAt(), left, p.getPaidAt());
    }
}
