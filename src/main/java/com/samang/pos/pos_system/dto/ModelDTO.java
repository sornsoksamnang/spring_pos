package com.samang.pos.pos_system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class ModelDTO  {
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;
    private Long brandId;
    private String name;
}
