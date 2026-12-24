package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ApprovalDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.service.AuthService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cashiers may discount up to the limit in Settings; more needs an admin's approval on the spot. */
@Component
@RequiredArgsConstructor
public class DiscountPolicy {
    private final AuthService authService;

    /** Returns the admin who approved it, or null when nobody had to. */
    public AppUser check(BigDecimal subtotal, BigDecimal discount, BigDecimal limitPercent, AppUser seller, ApprovalDTO approval) {
        if (seller.getRole() == Role.ADMIN || limitPercent == null) {
            return null;
        }
        BigDecimal most = Money.usd(subtotal.multiply(limitPercent).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
        if (discount.compareTo(most) <= 0) {
            return null;
        }
        if (approval == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "A discount over %s%% ($%s here) needs an admin's approval"
                    .formatted(limitPercent.stripTrailingZeros().toPlainString(), most));
        }
        return authService.verifyAdmin(approval);
    }
}
