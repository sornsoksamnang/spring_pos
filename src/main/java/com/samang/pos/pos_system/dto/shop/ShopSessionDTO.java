package com.samang.pos.pos_system.dto.shop;

import java.time.Instant;

public record ShopSessionDTO(String token, Instant expiresAt, ShopAccountDTO account) {
}
