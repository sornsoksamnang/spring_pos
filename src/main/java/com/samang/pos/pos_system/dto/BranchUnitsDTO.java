package com.samang.pos.pos_system.dto;


/** Units of one product in one branch. */
public record BranchUnitsDTO(Long branchId, String branchName, int units) {
}
