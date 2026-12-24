package com.samang.pos.pos_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** One cashier's time at the till, from opening the drawer to counting it at the end. Money is in dollars. */
@Data
@Entity
@Table(name = "shifts")
public class Shift {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "shift_id")
    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cashier_id")
    private AppUser cashier;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "opening_cash", nullable = false)
    private BigDecimal openingCash;

    /** Set when the shift closes: opening cash plus cash sales, minus cash refunds. */
    @Column(name = "expected_cash")
    private BigDecimal expectedCash;

    @Column(name = "counted_usd")
    private BigDecimal countedUsd;

    @Column(name = "counted_khr")
    private BigDecimal countedKhr;

    /** Both currencies counted, in dollars at the shift's exchange rate. */
    @Column(name = "counted_cash")
    private BigDecimal countedCash;

    @Column(name = "exchange_rate")
    private BigDecimal exchangeRate;

    @Column(name = "note")
    private String note;

    public boolean isOpen() {
        return closedAt == null;
    }
}
