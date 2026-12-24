package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.dto.ApprovalDTO;
import com.samang.pos.pos_system.security.LoginThrottle;
import com.samang.pos.pos_system.dto.LoginRequestDTO;
import com.samang.pos.pos_system.dto.LoginResponseDTO;
import com.samang.pos.pos_system.dto.UserDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.security.JwtService;
import com.samang.pos.pos_system.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginThrottle throttle;
    // Checked when the username doesn't exist, so a wrong username takes as long as a wrong password.
    private final String dummyHash;

    public AuthServiceImpl(AppUserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                           LoginThrottle throttle) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.throttle = throttle;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Override
    public LoginResponseDTO login(LoginRequestDTO request) {
        AppUser user = verify(request.getUsername(), request.getPassword());
        JwtService.IssuedToken token = jwtService.issue(user);
        return new LoginResponseDTO(token.value(), token.expiresAt(), UserDTO.from(user));
    }

    @Override
    public AppUser verify(String username, String password) {
        String account = "staff:" + username.trim();
        throttle.attempt(account);
        AppUser user = userRepository.findByUsernameIgnoreCase(username.trim()).orElse(null);
        boolean passwordOk = passwordEncoder.matches(password, user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !passwordOk) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        throttle.succeeded(account);
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is disabled");
        }
        return user;
    }

    @Override
    public AppUser verifyAdmin(ApprovalDTO approval) {
        AppUser admin;
        try {
            admin = verify(approval.username(), approval.password());
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.UNAUTHORIZED) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Wrong admin username or password");
            }
            throw e;
        }
        if (admin.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only an admin can approve this");
        }
        return admin;
    }
}
