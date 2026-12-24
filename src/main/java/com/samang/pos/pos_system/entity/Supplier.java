package com.samang.pos.pos_system.entity;

import jakarta.persistence.*;
import lombok.Data;

/** Who stock is bought from. */
@Data
@Entity
@Table(name = "suppliers")
public class Supplier {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "supplier_id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 120)
    private String name;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "note")
    private String note;

    @Column(name = "active", nullable = false)
    private boolean active = true;
}
