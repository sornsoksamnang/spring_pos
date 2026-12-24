package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** IMEI or serial numbers. */
public record SerialsDTO(@NotEmpty(message = "Enter at least one IMEI") @Size(max = 500) List<String> serials) {
}
