package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ChangePasswordDTO;
import com.samang.pos.pos_system.dto.CreateUserDTO;
import com.samang.pos.pos_system.dto.UpdateUserDTO;
import com.samang.pos.pos_system.dto.UserDTO;

import java.util.List;

public interface UserService {
    List<UserDTO> list();

    UserDTO create(CreateUserDTO dto);

    UserDTO update(Long userId, UpdateUserDTO dto);

    void resetPassword(Long userId, String newPassword);

    void changeOwnPassword(ChangePasswordDTO dto);
}
