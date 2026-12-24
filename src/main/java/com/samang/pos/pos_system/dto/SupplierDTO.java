package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Supplier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;


/** Who stock is bought from. */
public record SupplierDTO(Long id, @NotBlank(message = "Supplier name is required") @Size(max = 120) String name, @Size(max = 40) String phone,
        @Size(max = 255) String note, Boolean active) {
    public static SupplierDTO from(Supplier s) {
        return new SupplierDTO(s.getId(), s.getName(), s.getPhone(), s.getNote(), s.isActive());
    }
}
