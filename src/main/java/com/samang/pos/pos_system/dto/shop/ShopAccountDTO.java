package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.ShopAccount;

/** What a shopper sees about their own account. Never the password hash. */
public record ShopAccountDTO(Long id, String name, String phone) {
    public static ShopAccountDTO from(ShopAccount a) {
        return new ShopAccountDTO(a.getId(), a.getName(), a.getPhone());
    }
}
