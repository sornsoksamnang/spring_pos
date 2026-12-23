package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.config.BakongProperties;
import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.KhqrStatus;
import com.samang.pos.pos_system.entity.OnlineOrder;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.KhqrPaymentRepository;
import com.samang.pos.pos_system.repository.OnlineOrderRepository;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.util.Khqr;
import com.samang.pos.pos_system.util.Money;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Makes KHQRs and finds out from Bakong whether they've been paid.
 * Bakong is never asked inside a database transaction: an answer can take seconds, and connections are few.
 */
@Slf4j
@Service
public class KhqrServiceImpl implements KhqrService {
    /** A payment made in the QR's last seconds can reach Bakong's records a little later. */
    private static final Duration GRACE = Duration.ofMinutes(2);
    /** A shop QR not paid in this time was abandoned; the background check stops spending quota on it. */
    private static final Duration WATCH_WINDOW = Duration.ofHours(2);
    /** Don't hand a shopper a QR that runs out before they can open their banking app. */
    private static final Duration MIN_TIME_LEFT = Duration.ofSeconds(60);
    private static final String BILL_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final KhqrPaymentRepository paymentRepository;
    private final OnlineOrderRepository orderRepository;
    private final BakongClient bakong;
    private final BakongProperties properties;
    private final SettingsService settingsService;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    public KhqrServiceImpl(KhqrPaymentRepository paymentRepository, OnlineOrderRepository orderRepository,
                           BakongClient bakong, BakongProperties properties, SettingsService settingsService,
                           PlatformTransactionManager transactionManager) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.bakong = bakong;
        this.properties = properties;
        this.settingsService = settingsService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /** Enough time left to scan and pay; with short QRs (CEC uses 1 minute), half the QR's life. */
    private Duration minTimeLeft() {
        Duration half = properties.qrLifetime().dividedBy(2);
        return half.compareTo(MIN_TIME_LEFT) < 0 ? half : MIN_TIME_LEFT;
    }

    /** Staff can ask again this soon after any other check of the same QR. */
    private static final Duration VERIFY_EVERY = Duration.ofSeconds(10);

    @Override
    public boolean enabled() {
        return properties.configured();
    }

    @Override
    public boolean confirms() {
        return properties.canConfirm();
    }

    @Override
    public VerifyResult verifyOrderPayment(Long orderId) {
        OnlineOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getPaidAt() != null) {
            return new VerifyResult(true, "This order is already paid");
        }
        KhqrPayment latest = paymentRepository.findFirstByOrderIdOrderByCreatedAtDescIdDesc(orderId).orElse(null);
        if (latest == null) {
            return new VerifyResult(false, "The customer hasn't opened a KHQR for this order, so there's nothing to verify");
        }
        if (!confirms()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, properties.accessToken().isEmpty()
                    ? "Payments can't be verified: no Bakong token is set (BAKONG_ACCESS_TOKEN)"
                    : "Payments can't be verified: the Bakong token has expired. Renew it at api-bakong.nbc.gov.kh/register");
        }
        if (latest.getStatus() == KhqrStatus.PAID) {
            return new VerifyResult(true, "Paid by KHQR");
        }
        LocalDateTime now = now();
        boolean asked = Boolean.TRUE.equals(tx.execute(status -> {
            KhqrPayment p = paymentRepository.findByIdForUpdate(latest.getId()).orElseThrow();
            if (p.getLastCheckedAt() != null && p.getLastCheckedAt().plus(VERIFY_EVERY).isAfter(now)) {
                return false;
            }
            p.setLastCheckedAt(now);
            return true;
        }));
        if (!asked) {
            return new VerifyResult(false, "Bakong was asked a moment ago; try again in a few seconds");
        }
        BakongClient.Check check = bakong.checkByMd5(latest.getMd5(), false);
        if (check.outcome() == BakongClient.Outcome.PAID && matches(latest, check.transaction())) {
            markPaid(latest.getId(), check.transaction());
            return new VerifyResult(true, "Bakong confirmed the payment of $%s".formatted(latest.getAmount()));
        }
        return new VerifyResult(false, switch (check.outcome()) {
            case NOT_PAID -> "Bakong has no payment for this order's KHQR yet";
            case PAID -> "Bakong has a payment for this QR, but not of $%s to this account: check it before handing over"
                    .formatted(latest.getAmount());
            case UNKNOWN -> "Bakong couldn't be reached right now; try again in a minute";
        });
    }

    @Override
    public KhqrDTO forOrder(String orderCode) {
        requireEnabled();
        OnlineOrder order = findOrder(orderCode);
        KhqrPayment latest = paymentRepository.findFirstByOrderIdOrderByCreatedAtDescIdDesc(order.getId()).orElse(null);
        if (latest != null && latest.getStatus() == KhqrStatus.PENDING) {
            // Find out first whether the QR on screen was just paid, so the shopper is never asked to pay twice.
            latest = refresh(latest.getId());
        }
        if (latest != null && latest.getStatus() == KhqrStatus.PAID) {
            return KhqrDTO.from(latest, now());
        }

        BigDecimal total = OrderServiceImpl.totalOf(order, settingsService.current().getTaxRate());
        LocalDateTime now = now();
        if (latest != null && latest.getStatus() == KhqrStatus.PENDING && latest.getAmount().compareTo(total) == 0
                && latest.getExpiresAt().isAfter(now.plus(minTimeLeft()))) {
            return KhqrDTO.from(latest, now);
        }
        KhqrPayment created = tx.execute(status -> {
            OnlineOrder current = orderRepository.findById(order.getId()).orElseThrow();
            checkPayable(current);
            if (current.getPaidAt() != null) {
                throw new BadRequestException("This order is already paid");
            }
            KhqrPayment payment = newPayment(total, current.getCode(), now);
            payment.setOrder(current);
            return paymentRepository.save(payment);
        });
        return KhqrDTO.from(created, now);
    }

    @Override
    public Optional<KhqrDTO> orderPayment(String orderCode) {
        OnlineOrder order = findOrder(orderCode);
        return paymentRepository.findFirstByOrderIdOrderByCreatedAtDescIdDesc(order.getId())
                .map(latest -> KhqrDTO.from(refresh(latest.getId()), now()));
    }

    @Override
    public KhqrDTO forRegister(BigDecimal amount, AppUser cashier) {
        requireEnabled();
        if (!confirms()) {
            // The register only rings up a KHQR sale once Bakong confirms it.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "KHQR at the register needs a working Bakong token; take the QR payment the usual way");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("A KHQR needs an amount of at least $0.01");
        }
        LocalDateTime now = now();
        KhqrPayment payment = newPayment(Money.usd(amount), "POS-" + randomCode(8), now);
        payment.setCreatedBy(cashier);
        return KhqrDTO.from(paymentRepository.save(payment), now);
    }

    @Override
    public KhqrDTO registerPayment(Long paymentId) {
        return KhqrDTO.from(refresh(load(paymentId).getId()), now());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public KhqrPayment claimForSale(Long paymentId, BigDecimal total) {
        KhqrPayment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No KHQR payment has the id %d".formatted(paymentId)));
        if (payment.getStatus() != KhqrStatus.PAID) {
            throw new BadRequestException("Bakong hasn't confirmed this KHQR payment yet");
        }
        if (payment.getSale() != null) {
            throw new BadRequestException("This KHQR payment was already used for sale #%d".formatted(payment.getSale().getId()));
        }
        if (payment.getAmount().compareTo(total) != 0) {
            throw new BadRequestException("The customer paid $%s by KHQR, but the sale comes to $%s"
                    .formatted(payment.getAmount(), total));
        }
        return payment;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void attach(KhqrPayment payment, Sale sale) {
        payment.setSale(sale);
        paymentRepository.save(payment);
    }

    @Override
    public int checkPendingOrderPayments(int limit) {
        if (!confirms()) {
            return 0;
        }
        int paid = 0;
        for (KhqrPayment pending : paymentRepository.pendingOrderPayments(now().minus(WATCH_WINDOW), PageRequest.of(0, limit))) {
            if (refresh(pending.getId()).getStatus() == KhqrStatus.PAID) {
                paid++;
            }
        }
        return paid;
    }

    /**
     * Asks Bakong about a waiting QR, at most once per {@code pos.bakong.check-every} however many pages poll,
     * and records the answer. Returns the payment as it now stands. The first question waits one interval
     * after the QR is made: nobody pays within seconds, and Bakong's daily quota is small.
     */
    private KhqrPayment refresh(Long paymentId) {
        LocalDateTime now = now();
        // As in CEC: the first look after the QR runs out may go past the daily limit, so a payment made in
        // its last seconds is still picked up when the limit is used up.
        boolean[] lastLook = {false};
        KhqrPayment payment = tx.execute(status -> {
            KhqrPayment p = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
            LocalDateTime last = p.getLastCheckedAt() != null ? p.getLastCheckedAt() : p.getCreatedAt();
            if (p.getStatus() != KhqrStatus.PENDING || !confirms() || last.plus(properties.checkEvery()).isAfter(now)) {
                return null;
            }
            lastLook[0] = now.isAfter(p.getExpiresAt()) && !last.isAfter(p.getExpiresAt());
            p.setLastCheckedAt(now);
            return p;
        });
        if (payment == null) {
            return load(paymentId);
        }

        BakongClient.Check check = bakong.checkByMd5(payment.getMd5(), !lastLook[0]);
        if (check.outcome() == BakongClient.Outcome.PAID) {
            if (matches(payment, check.transaction())) {
                return markPaid(paymentId, check.transaction());
            }
        } else if (check.outcome() == BakongClient.Outcome.NOT_PAID && now.isAfter(payment.getExpiresAt().plus(GRACE))) {
            return tx.execute(status -> {
                KhqrPayment p = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
                if (p.getStatus() == KhqrStatus.PENDING) {
                    p.setStatus(KhqrStatus.EXPIRED);
                }
                return p;
            });
        }
        return load(paymentId);
    }

    /** The MD5 already ties Bakong's transaction to our QR; this guards against paying the wrong account or amount. */
    private boolean matches(KhqrPayment payment, BakongClient.Transaction t) {
        boolean amountOk = t.amount() != null && t.amount().compareTo(payment.getAmount()) == 0;
        boolean currencyOk = t.currency() == null || t.currency().equalsIgnoreCase(payment.getCurrency());
        boolean accountOk = t.toAccountId() == null || t.toAccountId().equalsIgnoreCase(properties.accountId());
        if (!(amountOk && currencyOk && accountOk)) {
            log.error("Bakong transaction {} for KHQR {} doesn't match it: {} {} to {}, expected {} {} to {}",
                    t.hash(), payment.getId(), t.amount(), t.currency(), t.toAccountId(),
                    payment.getAmount(), payment.getCurrency(), properties.accountId());
        }
        return amountOk && currencyOk && accountOk;
    }

    private KhqrPayment markPaid(Long paymentId, BakongClient.Transaction t) {
        return tx.execute(status -> {
            KhqrPayment p = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
            if (p.getStatus() == KhqrStatus.PAID) {
                return p;
            }
            // Even a QR that had been marked expired is paid if Bakong says so: the money has arrived.
            p.setStatus(KhqrStatus.PAID);
            p.setPaidAt(t.acknowledgedDateMs() != null ? toLocal(t.acknowledgedDateMs())
                    : t.createdDateMs() != null ? toLocal(t.createdDateMs()) : now());
            p.setBakongHash(t.hash());
            p.setPaidFrom(t.fromAccountId());
            if (p.getOrder() != null) {
                OnlineOrder order = orderRepository.findByIdForUpdate(p.getOrder().getId()).orElseThrow();
                if (order.getPaidAt() == null) {
                    order.setPaidAt(p.getPaidAt());
                    order.setPaidAmount(p.getAmount());
                }
                if (!order.getStatus().isOpen()) {
                    log.warn("Order {} is {} but was just paid by KHQR ({}): the customer needs a refund",
                            order.getCode(), order.getStatus(), t.hash());
                }
            }
            log.info("KHQR {} ({}) paid: ${} from {}, Bakong hash {}", p.getId(), p.getBillNumber(), p.getAmount(),
                    t.fromAccountId(), t.hash());
            return p;
        });
    }

    private KhqrPayment newPayment(BigDecimal amount, String billNumber, LocalDateTime now) {
        String merchantName = merchantName();
        Instant created = now.atZone(ZoneId.systemDefault()).toInstant();
        Khqr.Payload qr = Khqr.individual(properties.accountId(), merchantName, properties.merchantCity(),
                amount, Khqr.Currency.USD, billNumber, created, properties.qrLifetime());
        KhqrPayment payment = new KhqrPayment();
        payment.setQrString(qr.qr());
        payment.setMd5(qr.md5());
        payment.setAmount(amount);
        payment.setCurrency(Khqr.Currency.USD.name());
        payment.setBillNumber(billNumber);
        payment.setMerchantName(merchantName.length() > 25 ? merchantName.substring(0, 25) : merchantName);
        payment.setStatus(KhqrStatus.PENDING);
        payment.setCreatedAt(now);
        payment.setExpiresAt(LocalDateTime.ofInstant(qr.expiresAt(), ZoneId.systemDefault()));
        return payment;
    }

    private String merchantName() {
        if (properties.merchantName() != null && !properties.merchantName().isBlank()) {
            return properties.merchantName().trim();
        }
        String store = settingsService.current().getStoreName();
        return store == null || store.isBlank() ? "Shop" : store.trim();
    }

    private OnlineOrder findOrder(String code) {
        OnlineOrder order = orderRepository.findByCode(code == null ? "" : code.trim().toUpperCase())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No order has the code %s".formatted(code)));
        checkPayable(order);
        return order;
    }

    /** Only an order still waiting to be collected can be paid; one already paid shows its payment instead. */
    private static void checkPayable(OnlineOrder order) {
        if (order.getPaidAt() == null && !order.getStatus().isOpen()) {
            throw new BadRequestException("This order is %s, so it can't be paid online"
                    .formatted(order.getStatus().name().toLowerCase()));
        }
    }

    private KhqrPayment load(Long paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No KHQR payment has the id %d".formatted(paymentId)));
    }

    private void requireEnabled() {
        if (!enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "KHQR payments aren't set up on this shop yet");
        }
    }

    private String randomCode(int length) {
        StringBuilder code = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            code.append(BILL_ALPHABET.charAt(random.nextInt(BILL_ALPHABET.length())));
        }
        return code.toString();
    }

    /** Whole milliseconds: the database keeps no finer, so what's saved equals what's compared. */
    private static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static LocalDateTime toLocal(long epochMs) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault());
    }
}
