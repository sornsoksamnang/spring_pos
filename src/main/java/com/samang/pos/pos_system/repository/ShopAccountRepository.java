package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.ShopAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopAccountRepository extends JpaRepository<ShopAccount, Long> {
    Optional<ShopAccount> findByPhone(String phone);

    boolean existsByPhone(String phone);
}
