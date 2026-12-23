package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.service.KhqrService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Keeps asking Bakong about shop payments after the shopper closes the page, so an order paid by
 * KHQR shows as paid to staff even if nobody is looking at it. A few at a time, to spare the daily quota.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KhqrPaymentWatcher {
    private static final int PER_RUN = 5;

    private final KhqrService khqrService;

    @Scheduled(initialDelayString = "${pos.bakong.watch-initial-delay:PT1M}", fixedDelayString = "${pos.bakong.watch-delay:PT5M}")
    public void checkPendingOrderPayments() {
        if (!khqrService.enabled()) {
            return;
        }
        try {
            int paid = khqrService.checkPendingOrderPayments(PER_RUN);
            if (paid > 0) {
                log.info("{} online order(s) confirmed paid by KHQR", paid);
            }
        } catch (RuntimeException e) {
            log.warn("Checking KHQR payments failed; trying again next run", e);
        }
    }
}
