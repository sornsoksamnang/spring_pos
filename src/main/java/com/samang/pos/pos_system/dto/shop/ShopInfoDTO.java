package com.samang.pos.pos_system.dto.shop;

import java.math.BigDecimal;

/** What the shop page shows about the store. {@code khqr} says whether orders can be paid online by Bakong KHQR. */
public record ShopInfoDTO(String storeName, String address, String phone, BigDecimal taxRate, BigDecimal exchangeRate,
                          boolean khqr) {
}
