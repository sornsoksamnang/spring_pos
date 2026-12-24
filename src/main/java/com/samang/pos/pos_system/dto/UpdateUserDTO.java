package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Role;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Every field is optional: only the ones sent are changed. */
@Data
public class UpdateUserDTO {
    @Size(max = 100)
    private String fullName;
    private Role role;

    /** The branch they work in. */
    private Long branchId;
    private Boolean enabled;
}
