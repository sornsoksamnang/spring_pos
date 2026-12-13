package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChangePasswordDTO {
    /** Required when users change their own password; ignored when an admin resets someone else's. */
    private String currentPassword;

    @NotBlank(message = "New password can not be blank")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    private String newPassword;
}
