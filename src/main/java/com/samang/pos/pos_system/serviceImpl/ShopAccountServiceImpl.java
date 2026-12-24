package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.security.LoginThrottle;
import com.samang.pos.pos_system.dto.shop.ShopAccountDTO;
import com.samang.pos.pos_system.dto.shop.ShopLoginDTO;
import com.samang.pos.pos_system.dto.shop.ShopRegisterDTO;
import com.samang.pos.pos_system.dto.shop.ShopSessionDTO;
import com.samang.pos.pos_system.entity.ShopAccount;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.ShopAccountRepository;
import com.samang.pos.pos_system.security.JwtService;
import com.samang.pos.pos_system.service.ShopAccountService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopAccountServiceImpl implements ShopAccountService {
    private final ShopAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginThrottle throttle;
    // Checked when the phone has no account, so an unknown phone takes as long as a wrong password.
    private final String dummyHash;

    public ShopAccountServiceImpl(ShopAccountRepository accountRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                                  LoginThrottle throttle) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.throttle = throttle;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Override
    @Transactional
    public ShopSessionDTO register(ShopRegisterDTO request) {
        String phone = OrderServiceImpl.normalizePhone(request.phone());
        if (accountRepository.existsByPhone(phone)) {
            throw new BadRequestException("This phone number already has an account. Sign in instead.");
        }
        ShopAccount account = new ShopAccount();
        account.setName(request.name().trim().replaceAll("\\s+", " "));
        account.setPhone(phone);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        try {
            account = accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups for the same phone at once: the unique constraint decides.
            throw new BadRequestException("This phone number already has an account. Sign in instead.");
        }
        return session(account);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopSessionDTO login(ShopLoginDTO request) {
        String phone = request.phone().replaceAll("[\\s-]", "");
        throttle.attempt("shopper:" + phone);
        ShopAccount account = accountRepository.findByPhone(phone).orElse(null);
        boolean passwordOk = passwordEncoder.matches(request.password(), account != null ? account.getPasswordHash() : dummyHash);
        if (account == null || !passwordOk) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong phone number or password");
        }
        throttle.succeeded("shopper:" + phone);
        return session(account);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopAccountDTO get(Long accountId) {
        return accountRepository.findById(accountId).map(ShopAccountDTO::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again"));
    }

    @Override
    @Transactional
    public ShopAccountDTO rename(Long accountId, String name) {
        ShopAccount account = find(accountId);
        account.setName(name.trim().replaceAll("\\s+", " "));
        return ShopAccountDTO.from(accountRepository.save(account));
    }

    @Override
    @Transactional
    public void changePassword(Long accountId, String currentPassword, String newPassword) {
        ShopAccount account = find(accountId);
        if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            throw new BadRequestException("Your current password is wrong");
        }
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        accountRepository.save(account);
    }

    private ShopAccount find(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again"));
    }

    private ShopSessionDTO session(ShopAccount account) {
        JwtService.IssuedToken token = jwtService.issueForShopper(account);
        return new ShopSessionDTO(token.value(), token.expiresAt(), ShopAccountDTO.from(account));
    }
}
