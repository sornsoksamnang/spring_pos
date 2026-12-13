package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ChangePasswordDTO;
import com.samang.pos.pos_system.dto.CreateUserDTO;
import com.samang.pos.pos_system.dto.UpdateUserDTO;
import com.samang.pos.pos_system.dto.UserDTO;
import com.samang.pos.pos_system.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin only (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("users")
public class UserController {
    private final UserService userService;

    @GetMapping
    public ResponseEntity<List<UserDTO>> list() {
        return ResponseEntity.ok(userService.list());
    }

    @PostMapping
    public ResponseEntity<UserDTO> create(@Valid @RequestBody CreateUserDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(dto));
    }

    @PutMapping("{userId}")
    public ResponseEntity<UserDTO> update(@PathVariable("userId") Long userId, @Valid @RequestBody UpdateUserDTO dto) {
        return ResponseEntity.ok(userService.update(userId, dto));
    }

    @PutMapping("{userId}/password")
    public ResponseEntity<Void> resetPassword(@PathVariable("userId") Long userId, @Valid @RequestBody ChangePasswordDTO dto) {
        userService.resetPassword(userId, dto.getNewPassword());
        return ResponseEntity.noContent().build();
    }
}
