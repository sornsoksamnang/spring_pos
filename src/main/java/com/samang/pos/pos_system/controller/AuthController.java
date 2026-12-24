package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ApprovalDTO;
import com.samang.pos.pos_system.dto.ChangePasswordDTO;
import com.samang.pos.pos_system.dto.LoginRequestDTO;
import com.samang.pos.pos_system.dto.LoginResponseDTO;
import com.samang.pos.pos_system.dto.UserDTO;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.AuthService;
import com.samang.pos.pos_system.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("auth")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;
    private final CurrentUser currentUser;

    @PostMapping("login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /** For signed-in staff: is this an admin's sign-in? 204 when it is. Used to approve something at the till. */
    @PostMapping("verify-admin")
    public ResponseEntity<Void> verifyAdmin(@Valid @RequestBody ApprovalDTO approval) {
        authService.verifyAdmin(approval);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("me")
    public ResponseEntity<UserDTO> me() {
        return ResponseEntity.ok(UserDTO.from(currentUser.get()));
    }

    @PutMapping("me/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        userService.changeOwnPassword(dto);
        return ResponseEntity.noContent().build();
    }
}
