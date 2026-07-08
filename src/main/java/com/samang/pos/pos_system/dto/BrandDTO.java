package com.samang.pos.pos_system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class BrandDTO {
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private Integer id;
    private String name;
}
