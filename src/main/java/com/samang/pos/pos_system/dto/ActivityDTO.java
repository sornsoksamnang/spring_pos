package com.samang.pos.pos_system.dto;

import java.time.LocalDateTime;

/** One line of the activity log. */
public record ActivityDTO(Long id, String username, String action, String detail, LocalDateTime createdAt) {
}
