package com.samang.pos.pos_system.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** KHQR settings, and the scheduler that keeps checking shop payments after the shopper closes the page. */
@Slf4j
@Configuration
@EnableScheduling
@EnableConfigurationProperties(BakongProperties.class)
public class BakongConfig {

    /** Says at startup whether KHQR is on, and warns before the 90-day Bakong token runs out. */
    @Bean
    ApplicationRunner bakongStatus(BakongProperties props) {
        return args -> {
            if (props.accountId().isEmpty()) {
                log.info("KHQR payments are off: set BAKONG_ACCOUNT_ID (or BAKONG_ACCOUNT_USERNAME) to take them");
                return;
            }
            if (props.accessToken().isEmpty()) {
                log.warn("KHQR is shown in the shop for {}, but payments can't be confirmed: set BAKONG_ACCESS_TOKEN "
                        + "(from https://api-bakong.nbc.gov.kh/register). KHQR at the register stays off.", props.accountId());
                return;
            }
            Instant now = Instant.now();
            var expires = props.tokenExpiresAt();
            String when = expires.map(e -> e.atZone(ZoneId.systemDefault()).toLocalDate().toString()).orElse("?");
            if (props.tokenExpired(now)) {
                log.warn("KHQR is shown in the shop for {}, but payments CAN'T BE CONFIRMED: the Bakong token expired on {}. "
                        + "Get a new one at https://api-bakong.nbc.gov.kh/register, put it in BAKONG_ACCESS_TOKEN and restart. "
                        + "Until then check customers' bank receipts at the counter; KHQR at the register stays off.",
                        props.accountId(), when);
            } else if (expires.isPresent() && expires.get().isBefore(now.plus(Duration.ofDays(14)))) {
                log.warn("KHQR payments are on for {}, but the Bakong token expires on {}: renew it at "
                        + "https://api-bakong.nbc.gov.kh/register before then.", props.accountId(), when);
            } else {
                log.info("KHQR payments are on for {} (token valid until {})", props.accountId(), when);
            }
        };
    }
}
