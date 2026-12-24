package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ApprovalDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.dto.LoginRequestDTO;
import com.samang.pos.pos_system.dto.LoginResponseDTO;

public interface AuthService {
    LoginResponseDTO login(LoginRequestDTO request);

    /** The enabled user with this password; wrong ones are refused and counted against the sign-in limit. */
    AppUser verify(String username, String password);

    /** The admin whose sign-in was typed at the till. Never answers 401: that would sign the cashier out. */
    AppUser verifyAdmin(ApprovalDTO approval);
}
