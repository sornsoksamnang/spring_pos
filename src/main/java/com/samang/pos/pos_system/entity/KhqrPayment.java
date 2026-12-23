package com.samang.pos.pos_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One KHQR shown to a customer: for an online order, or for a sale at the register.
 * Bakong finds the payment by the MD5 of the exact QR text, so both are kept.
 */
@Data
@Entity
@Table(name = "khqr_payments")
public class KhqrPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long id;

    @Column(name = "md5", nullable = false, unique = true, length = 32)
    private String md5;

    @Column(name = "qr_string", nullable = false, length = 512)
    private String qrString;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "bill_number", nullable = false, length = 25)
    private String billNumber;

    @Column(name = "merchant_name", nullable = false, length = 25)
    private String merchantName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private KhqrStatus status = KhqrStatus.PENDING;

    /** The online order it pays, for shop payments. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private OnlineOrder order;

    /** The sale it paid for, once rung up. A payment pays for one sale only. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;

    /** The cashier who showed it, for register payments. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** Last time Bakong was asked about it, to keep within Bakong's daily quota. */
    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    /** Bakong's transaction hash, to look the payment up in the bank's records. */
    @Column(name = "bakong_hash", length = 100)
    private String bakongHash;

    /** The account that paid, e.g. customer@abaa. */
    @Column(name = "paid_from", length = 100)
    private String paidFrom;
}
