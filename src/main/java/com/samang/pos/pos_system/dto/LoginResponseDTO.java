package com.samang.pos.pos_system.dto;

import java.time.Instant;

public record LoginResponseDTO(String token, Instant expiresAt, UserDTO user) {
}
