package com.samang.pos.pos_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** The shop's details, printed on receipts. There is only ever one row. */
@Data
@Entity
@Table(name = "store_settings")
public class StoreSettings {
    public static final long ID = 1L;

    @Id
    @Column(name = "id")
    private Long id = ID;

    @Column(name = "store_name", length = 120)
    private String storeName;

    @Column(name = "address")
    private String address;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "receipt_footer")
    private String receiptFooter;

    /** VAT in percent, added on top of the price after discount. 0 means no tax line. */
    @Column(name = "tax_rate", nullable = false)
    private BigDecimal taxRate = BigDecimal.ZERO;

    /** The biggest discount, in percent of the subtotal, a cashier may give without an admin. */
    @Column(name = "max_cashier_discount", nullable = false)
    private BigDecimal maxCashierDiscount = BigDecimal.valueOf(20);

    @Column(name = "points_per_dollar", nullable = false)
    private BigDecimal pointsPerDollar = BigDecimal.ZERO;

    @Column(name = "point_value", nullable = false)
    private BigDecimal pointValue = new BigDecimal("0.01");

    /** Riel for one US dollar. */
    @Column(name = "exchange_rate")
    private BigDecimal exchangeRate;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
