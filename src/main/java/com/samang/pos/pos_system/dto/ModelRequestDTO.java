package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A new model: brandId is required when creating and ignored when renaming. */
public record ModelRequestDTO(
        @NotNull(message = "Choose the brand this model belongs to", groups = Create.class) Long brandId,
        @NotBlank(message = "Model name is required")
        @Size(max = 50, message = "Model name can be at most 50 characters") String name) {

    /** Validation group for checks that only apply when creating. */
    public interface Create {
    }
}
