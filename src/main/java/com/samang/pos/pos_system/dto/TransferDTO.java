package com.samang.pos.pos_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Moves stock from one branch to another. */
public record TransferDTO(@NotNull(message = "Choose where from") Long fromBranchId, @NotNull(message = "Choose where to") Long toBranchId,
        @NotEmpty(message = "Choose at least one product") List<@Valid ProductSoldDTO> lines, @Size(max = 200) String note) {
}
