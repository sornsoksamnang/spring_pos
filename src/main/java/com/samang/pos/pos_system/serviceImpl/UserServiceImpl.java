package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ChangePasswordDTO;
import com.samang.pos.pos_system.dto.CreateUserDTO;
import com.samang.pos.pos_system.dto.UpdateUserDTO;
import com.samang.pos.pos_system.dto.UserDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.security.CurrentUser;
import com.samang.pos.pos_system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final Branches branches;
    private final ActivityLog activity;

    @Override
    public List<UserDTO> list() {
        return userRepository.findAll(Sort.by("username")).stream().map(UserDTO::from).toList();
    }

    @Override
    @Transactional
    public UserDTO create(CreateUserDTO dto) {
        if (userRepository.existsByUsernameIgnoreCase(dto.getUsername())) {
            throw new ApiException(HttpStatus.CONFLICT, "Username [%s] is already taken".formatted(dto.getUsername()));
        }
        AppUser user = new AppUser();
        user.setUsername(dto.getUsername());
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setFullName(dto.getFullName());
        user.setRole(dto.getRole());
        if (dto.getBranchId() != null) user.setBranch(branches.open(dto.getBranchId()));
        activity.record("USER_CREATED", "%s as %s".formatted(user.getUsername(), user.getRole()));
        return UserDTO.from(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDTO update(Long userId, UpdateUserDTO dto) {
        AppUser user = getUser(userId);
        boolean losesAdmin = user.getRole() == Role.ADMIN && user.isEnabled()
                && ((dto.getRole() != null && dto.getRole() != Role.ADMIN)
                || (dto.getEnabled() != null && !dto.getEnabled()));
        if (losesAdmin && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new BadRequestException("Can not remove or disable the last admin");
        }
        if (dto.getFullName() != null) user.setFullName(dto.getFullName());
        if (dto.getRole() != null) user.setRole(dto.getRole());
        if (dto.getEnabled() != null) user.setEnabled(dto.getEnabled());
        if (dto.getBranchId() != null) user.setBranch(branches.open(dto.getBranchId()));
        activity.record("USER_CHANGED", "%s: %s, %s".formatted(user.getUsername(), user.getRole(), user.isEnabled() ? "enabled" : "disabled"));
        return UserDTO.from(userRepository.save(user));
    }

    @Override
    @Transactional
    public void resetPassword(Long userId, String newPassword) {
        AppUser user = getUser(userId);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        activity.record("PASSWORD_RESET", user.getUsername());
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void changeOwnPassword(ChangePasswordDTO dto) {
        AppUser user = currentUser.get();
        if (dto.getCurrentPassword() == null
                || !passwordEncoder.matches(dto.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is wrong");
        }
        user.setPasswordHash(passwordEncoder.encode(dto.getNewPassword()));
        userRepository.save(user);
    }

    private AppUser getUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new ResponeNotFoundException("User", userId));
    }
}
