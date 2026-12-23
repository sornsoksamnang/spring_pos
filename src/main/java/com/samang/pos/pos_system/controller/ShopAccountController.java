package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.shop.ShopAccountDTO;
import com.samang.pos.pos_system.dto.shop.ShopLoginDTO;
import com.samang.pos.pos_system.dto.shop.ShopNameDTO;
import com.samang.pos.pos_system.dto.shop.ShopPasswordDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopRegisterDTO;
import com.samang.pos.pos_system.dto.shop.ShopSessionDTO;
import com.samang.pos.pos_system.security.JwtService;
import com.samang.pos.pos_system.service.OrderService;
import com.samang.pos.pos_system.service.ShopAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Shopper accounts on the public shop. Register and login are public; the rest needs a shopper token. */
@RestController
@RequiredArgsConstructor
@RequestMapping("shop/account")
public class ShopAccountController {
    private final ShopAccountService accountService;
    private final OrderService orderService;

    @PostMapping("register")
    public ResponseEntity<ShopSessionDTO> register(@Valid @RequestBody ShopRegisterDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.register(request));
    }

    @PostMapping("login")
    public ResponseEntity<ShopSessionDTO> login(@Valid @RequestBody ShopLoginDTO request) {
        return ResponseEntity.ok(accountService.login(request));
    }

    @GetMapping("me")
    public ResponseEntity<ShopAccountDTO> me(Authentication auth) {
        return ResponseEntity.ok(accountService.get(shopperId(auth)));
    }

    @PutMapping("me")
    public ResponseEntity<ShopAccountDTO> rename(Authentication auth, @Valid @RequestBody ShopNameDTO request) {
        return ResponseEntity.ok(accountService.rename(shopperId(auth), request.name()));
    }

    @PutMapping("me/password")
    public ResponseEntity<Void> changePassword(Authentication auth, @Valid @RequestBody ShopPasswordDTO request) {
        accountService.changePassword(shopperId(auth), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("orders")
    public ResponseEntity<List<ShopOrderDTO>> orders(Authentication auth) {
        return ResponseEntity.ok(orderService.ordersOf(shopperId(auth)));
    }

    /** The account id on a shopper token, or null for anyone else (signed out, or staff). */
    static Long shopperId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt
                && JwtService.SHOPPER_ROLE.equals(jwt.getClaimAsString(JwtService.ROLE_CLAIM))) {
            Object id = jwt.getClaim(JwtService.USER_ID_CLAIM);
            return id instanceof Number n ? n.longValue() : null;
        }
        return null;
    }
}
