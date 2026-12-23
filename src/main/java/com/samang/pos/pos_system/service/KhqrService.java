package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.Sale;

import java.math.BigDecimal;
import java.util.Optional;

/** Bakong KHQR payments, for online orders and for sales at the register. */
public interface KhqrService {
    /** True once a Bakong account and token are set; until then nobody is offered KHQR. */
    boolean enabled();

    /** Bakong can confirm payments (a working token): needed for KHQR at the register. */
    boolean confirms();

    /**
     * Staff's "Verify payment" on an online order, as in CEC-Electronic: ask Bakong now about the order's latest
     * KHQR, past the daily check limit, at most once every 10 seconds per order.
     */
    VerifyResult verifyOrderPayment(Long orderId);

    record VerifyResult(boolean paid, String message) {
    }

    /** Public: the QR for an open, unpaid order, reusing the one already shown while it can still be paid. */
    KhqrDTO forOrder(String orderCode);

    /** Public: the order's latest QR, after asking Bakong whether it has been paid; empty if none was made yet. */
    Optional<KhqrDTO> orderPayment(String orderCode);

    /** Staff: a QR for this amount, shown to the customer at the register. */
    KhqrDTO forRegister(BigDecimal amount, AppUser cashier);

    /** Staff: a register QR, after asking Bakong whether it has been paid. */
    KhqrDTO registerPayment(Long paymentId);

    /**
     * Within the sale's transaction: checks the payment is paid, unused, and for exactly {@code total}.
     * Call {@link #attach} with the saved sale afterwards.
     */
    KhqrPayment claimForSale(Long paymentId, BigDecimal total);

    void attach(KhqrPayment payment, Sale sale);

    /** Background: asks Bakong about shop payments still waiting, newest first. Returns how many were paid. */
    int checkPendingOrderPayments(int limit);
}
