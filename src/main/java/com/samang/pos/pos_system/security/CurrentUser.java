package com.samang.pos.pos_system.security;

import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Looks up the signed-in user for the current request. */
@Component
@RequiredArgsConstructor
public class CurrentUser {
    private final AppUserRepository userRepository;

    public AppUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please log in");
        }
        AppUser user = userRepository.findByUsernameIgnoreCase(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in"));
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is disabled");
        }
        return user;
    }
}
