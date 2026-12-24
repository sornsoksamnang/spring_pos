package com.samang.pos.pos_system.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Entity
@Table(name = "products" ,
        uniqueConstraints = {@UniqueConstraint(columnNames={"model_id","color_id"})} )
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_id")
    private Long id;

    @Column(name = "product_name", unique = true)
    private String name;

    @Column(name = "available_unit")
    private Integer availableUnit;

    @Column(name = "image_path")
    private String imagePath;

    /** What the scanner reads: EAN/UPC barcode or the shop's own SKU. */
    @Column(name = "barcode", unique = true, length = 64)
    private String barcode;

    @ManyToOne
    @JoinColumn(name = "model_id")
    private Model model;

    @ManyToOne
    @JoinColumn(name = "color_id")
    private Color color;

    /** False once discontinued: kept for its history, but not sold or shown in the shop. */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "tracks_serial", nullable = false)
    private boolean tracksSerial;

    @Column(name = "warranty_months")
    private Integer warrantyMonths;

    //set sale price
    @DecimalMin(value = "0.001", message = "Price must be greater then 0")
    @Column(name = "sale_price")
    private BigDecimal salePrice;
}
