package com.samang.pos.pos_system.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/** A sale put aside at the till. The cart is the till's own JSON; stock is not reserved. */
@Data
@Entity
@Table(name = "held_sales")
public class HeldSale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "held_sale_id")
    private Long id;

    @Column(name = "label", nullable = false, length = 100)
    private String label;

    @Column(name = "cart", nullable = false, length = 20000)
    private String cart;

    @Column(name = "item_count", nullable = false)
    private Integer itemCount;

    @Column(name = "total", nullable = false)
    private BigDecimal total;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
