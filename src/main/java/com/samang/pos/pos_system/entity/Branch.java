package com.samang.pos.pos_system.entity;

import jakarta.persistence.*;
import lombok.Data;

/** A shop. The main one always exists; stock that is not in another branch is there. */
@Data
@Entity
@Table(name = "branches")
public class Branch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "branch_id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "address")
    private String address;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "is_main", nullable = false)
    private boolean main;

    @Column(name = "active", nullable = false)
    private boolean active = true;
}
