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

    /** Riel for one US dollar. */
    @Column(name = "exchange_rate")
    private BigDecimal exchangeRate;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
