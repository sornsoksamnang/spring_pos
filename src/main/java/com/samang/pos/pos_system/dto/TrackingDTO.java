package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;


/** Whether each unit has an IMEI, and the warranty that starts when it is sold. */
public record TrackingDTO(@NotNull Boolean tracksSerial, @Min(value = 0, message = "Warranty can not be negative") @Max(value = 120, message = "Warranty can be at most 120 months") Integer warrantyMonths) {
}
