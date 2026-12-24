package com.samang.pos.pos_system.dto;

import com.samang.pos.pos_system.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateUserDTO {
    @NotBlank(message = "Username can not be blank")
    @Pattern(regexp = "^[a-zA-Z0-9._-]{3,50}$", message = "Username must be 3-50 letters, numbers, dot, dash or underscore")
    private String username;

    @NotBlank(message = "Password can not be blank")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    private String password;

    @Size(max = 100)
    private String fullName;

    @NotNull(message = "Role can not be null")
    private Role role;

    /** The branch they work in. */
    private Long branchId;
}
