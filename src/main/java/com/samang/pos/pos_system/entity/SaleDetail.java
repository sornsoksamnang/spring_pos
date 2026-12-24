package com.samang.pos.pos_system.entity;

import java.time.LocalDate;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "salesDetails")
public class SaleDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sale_detail_id")
    private Long id;

    @ManyToOne
    @JoinColumn(name = "sale_id")
    private Sale sale;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "sale_amount")
    private BigDecimal amount;

    @Column(name = "discount_amount")
    private BigDecimal discountAmount;

    @Column(name = "promotion_amount")
    private BigDecimal promotionAmount;

    @Column(name = "promotion_name", length = 100)
    private String promotionName;

    @Column(name = "serials", length = 4000)
    private String serials;

    @Column(name = "warranty_until")
    private LocalDate warrantyUntil;

    @Column
    private Integer unit;


}
