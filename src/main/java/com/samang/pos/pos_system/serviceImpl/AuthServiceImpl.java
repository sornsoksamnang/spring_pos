package com.samang.pos.pos_system.serviceImpl;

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
    // Checked when the username doesn't exist, so a wrong username takes as long as a wrong password.
    private final String dummyHash;

    public AuthServiceImpl(AppUserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Override
    public LoginResponseDTO login(LoginRequestDTO request) {
        AppUser user = userRepository.findByUsernameIgnoreCase(request.getUsername().trim()).orElse(null);
        boolean passwordOk = passwordEncoder.matches(request.getPassword(),
                user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !passwordOk) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is disabled");
        }
        JwtService.IssuedToken token = jwtService.issue(user);
        return new LoginResponseDTO(token.value(), token.expiresAt(), UserDTO.from(user));
    }
}
