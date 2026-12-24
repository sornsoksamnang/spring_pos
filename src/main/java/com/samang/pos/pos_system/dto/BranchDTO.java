package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Branch;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;


/** A branch. The main one can be renamed but not closed. */
public record BranchDTO(Long id, @NotBlank(message = "Branch name is required") @Size(max = 100) String name,
        @Size(max = 255) String address, @Size(max = 40) String phone, Boolean main, Boolean active) {
    public static BranchDTO from(Branch b) {
        return new BranchDTO(b.getId(), b.getName(), b.getAddress(), b.getPhone(), b.isMain(), b.isActive());
    }
}
