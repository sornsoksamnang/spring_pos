package com.samang.pos.pos_system.dto.shop;

import java.math.BigDecimal;

/**
 * What a shopper narrowed the shop down to. Every part is optional.
 *
 * @param brand exact brand name, any case
 * @param color exact colour name, any case
 * @param sort  {@code price_asc}, {@code price_desc}, {@code newest}, or anything else for by name
 */
public record ShopFilter(String q, String brand, String color, BigDecimal minPrice, BigDecimal maxPrice,
                         boolean inStock, String sort) {
}
