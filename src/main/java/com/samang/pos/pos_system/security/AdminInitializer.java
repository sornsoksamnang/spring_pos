package com.samang.pos.pos_system.security;

import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** On an empty database, creates the first admin from POS_ADMIN_USERNAME / POS_ADMIN_PASSWORD. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        String username = properties.adminUsername();
        String password = properties.adminPassword();
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("No users exist and POS_ADMIN_USERNAME / POS_ADMIN_PASSWORD are not set: nobody can log in yet.");
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername(username.trim());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName("Administrator");
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
        log.info("Created first admin user '{}'", admin.getUsername());
    }
}
