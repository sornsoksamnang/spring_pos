package com.samang.pos.pos_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** A shopper's account on the public shop. Not staff: see {@link AppUser} for those. */
@Getter
@Setter
@Entity
@Table(name = "shop_accounts")
public class ShopAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_id")
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** Digits only (and an optional leading +), as the shop stores phone numbers. Used to sign in. */
    @Column(name = "phone", nullable = false, unique = true, length = 40)
    private String phone;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
