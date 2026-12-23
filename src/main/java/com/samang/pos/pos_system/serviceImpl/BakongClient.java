package com.samang.pos.pos_system.serviceImpl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.samang.pos.pos_system.config.BakongProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;

/**
 * Asks the Bakong Open API whether a KHQR has been paid. It never throws. It tells "Bakong says not paid"
 * apart from "couldn't find out" (no budget left, Bakong unreachable, an error), because only the first
 * may let a QR expire; after the second the caller just asks again later.
 */
@Slf4j
@Component
public class BakongClient {
    private static final int ATTEMPTS = 3;

    private final BakongProperties properties;
    private final RestClient http;
    private LocalDate budgetDay = LocalDate.now();
    private int checksToday;
    private boolean warnedToday;

    @Autowired
    public BakongClient(BakongProperties properties) {
        this(properties, RestClient.builder().requestFactory(withTimeouts()));
    }

    /** For tests, which bind a mock server to the builder. */
    BakongClient(BakongProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.http = builder.baseUrl(properties.baseUrl()).build();
    }

    private static JdkClientHttpRequestFactory withTimeouts() {
        HttpClient jdk = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }

    /** What Bakong reports about a paid KHQR. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Transaction(String hash, String fromAccountId, String toAccountId, String currency,
                              BigDecimal amount, String description, Long createdDateMs, Long acknowledgedDateMs) {
    }

    public enum Outcome { PAID, NOT_PAID, UNKNOWN }

    /** {@code transaction} is set only when PAID. */
    public record Check(Outcome outcome, Transaction transaction) {
        static final Check NOT_PAID = new Check(Outcome.NOT_PAID, null);
        static final Check UNKNOWN = new Check(Outcome.UNKNOWN, null);
    }

    /** Bakong's errorCode for "Transaction could not be found": nobody has paid this QR yet. */
    private static final int NOT_FOUND = 1;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Answer(Integer responseCode, String responseMessage, Integer errorCode, Transaction data) {
    }

    /** Whether the KHQR with this MD5 has been paid, and Bakong's transaction when it has. */
    public Check checkByMd5(String md5) {
        return checkByMd5(md5, true);
    }

    /**
     * As CEC-Electronic does, a check a person asked for (staff pressing "Verify payment") or the one last look
     * when a QR runs out may go past {@code daily-check-limit}: those are few, and the limit is there to stop
     * runaway polling. They still count, so polling stops sooner. Bakong's own daily quota still applies.
     */
    public Check checkByMd5(String md5, boolean enforceBudget) {
        if (md5 == null || !md5.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("Not an MD5: " + md5);
        }
        if (!properties.canConfirm() || !spendOneCheck(enforceBudget)) {
            return Check.UNKNOWN;
        }
        // A String body goes out with a Content-Length, as the reference integration sends it; a Map would
        // be streamed chunked, which an API gateway may refuse. md5 is checked hex, so it needs no escaping.
        String body = "{\"md5\":\"" + md5 + "\"}";
        for (int attempt = 1; ; attempt++) {
            try {
                Answer answer = http.post()
                        .uri("/check_transaction_by_md5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + properties.accessToken())
                        .body(body)
                        .exchange((request, response) -> {
                            if (response.getStatusCode().is2xxSuccessful()) {
                                return response.bodyTo(Answer.class);
                            }
                            log.warn("Bakong check_transaction_by_md5 answered HTTP {}", response.getStatusCode().value());
                            return null;
                        });
                if (answer == null) {
                    return Check.UNKNOWN;
                }
                if (answer.responseCode() != null && answer.responseCode() == 0 && answer.data() != null) {
                    return new Check(Outcome.PAID, answer.data());
                }
                if (answer.errorCode() != null && answer.errorCode() == NOT_FOUND) {
                    return Check.NOT_PAID;
                }
                // e.g. error 17, the token's daily limit, or an expired token: worth a look in the logs.
                log.warn("Bakong check_transaction_by_md5: {} (error {})", answer.responseMessage(), answer.errorCode());
                return Check.UNKNOWN;
            } catch (ResourceAccessException e) {
                // DNS hiccups and timeouts happen on the way to Bakong; try again before giving up on this check.
                if (attempt >= ATTEMPTS) {
                    log.warn("Couldn't reach Bakong after {} tries: {}", ATTEMPTS, e.getMessage());
                    return Check.UNKNOWN;
                }
                pause(attempt);
            } catch (RuntimeException e) {
                log.warn("Bakong check_transaction_by_md5 failed: {}", e.getMessage());
                return Check.UNKNOWN;
            }
        }
    }

    /** Checks made today, all QRs together. */
    public synchronized int checksToday() {
        rollBudgetDay();
        return checksToday;
    }

    /**
     * Bakong caps a token at a number of checks per day; past it, every check fails until midnight and
     * no payment can be confirmed. Staying under our own lower limit keeps that from ever happening.
     */
    private synchronized boolean spendOneCheck(boolean enforceBudget) {
        rollBudgetDay();
        int limit = properties.dailyCheckLimit();
        if (enforceBudget && limit > 0 && checksToday >= limit) {
            if (!warnedToday) {
                log.warn("Reached {} Bakong checks today (pos.bakong.daily-check-limit); no more until tomorrow", limit);
                warnedToday = true;
            }
            return false;
        }
        checksToday++;
        return true;
    }

    private void rollBudgetDay() {
        LocalDate today = LocalDate.now();
        if (!today.equals(budgetDay)) {
            budgetDay = today;
            checksToday = 0;
            warnedToday = false;
        }
    }

    private static void pause(int attempt) {
        try {
            Thread.sleep(500L * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
