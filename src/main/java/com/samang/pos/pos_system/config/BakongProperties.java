package com.samang.pos.pos_system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Settings under "pos.bakong", for taking KHQR payments. As in CEC-Electronic, the QR itself is made
 * locally and needs only {@code accountId}: the shop offers KHQR as soon as it is set. Confirming a
 * payment asks Bakong and needs an {@code accessToken} that hasn't expired; without one, staff take the
 * customer's word (and bank receipt) at the counter, and the register keeps its plain QR sale.
 *
 * @param accountId       the Bakong account paid into, e.g. {@code shop_name@aclb} (env BAKONG_ACCOUNT_ID)
 * @param accessToken     Bakong Open API token, from https://api-bakong.nbc.gov.kh/register (env BAKONG_ACCESS_TOKEN).
 *                        It expires after 90 days and must be renewed there.
 * @param merchantName    the name the paying app shows; the store name from Settings when blank
 * @param merchantCity    shown in the paying app
 * @param baseUrl         Bakong Open API
 * @param qrLifetime      how long a QR can be paid before the banking app refuses it
 * @param checkEvery      at most one question to Bakong per QR in this time, however often pages poll
 * @param dailyCheckLimit questions to Bakong per day, all QRs together; 0 for no limit. Keep it under the
 *                        token's own daily quota (100 for a self-registered token) so the app never hits it.
 */
@ConfigurationProperties(prefix = "pos.bakong")
public record BakongProperties(
        String accountId,
        String accessToken,
        String merchantName,
        String merchantCity,
        String baseUrl,
        Duration qrLifetime,
        Duration checkEvery,
        Integer dailyCheckLimit) {

    public BakongProperties {
        accountId = accountId == null ? "" : accountId.trim();
        accessToken = accessToken == null ? "" : accessToken.trim();
        merchantCity = merchantCity == null || merchantCity.isBlank() ? "Phnom Penh" : merchantCity.trim();
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://api-bakong.nbc.gov.kh/v1" : baseUrl.replaceAll("/+$", "");
        qrLifetime = qrLifetime == null ? Duration.ofMinutes(10) : qrLifetime;
        checkEvery = checkEvery == null ? Duration.ofSeconds(15) : checkEvery;
        dailyCheckLimit = dailyCheckLimit == null ? 90 : dailyCheckLimit;
        if (!accountId.isEmpty() && !accountId.contains("@")) {
            throw new IllegalStateException("pos.bakong.account-id (env BAKONG_ACCOUNT_ID) looks like name@bank, e.g. shop_name@aclb");
        }
    }

    private static final Pattern EXP = Pattern.compile("\"exp\"\\s*:\\s*(\\d+)");

    /** A KHQR can be made: the shop offers it. */
    public boolean configured() {
        return !accountId.isEmpty();
    }

    /** Bakong can be asked whether a KHQR was paid: a token that hasn't expired. */
    public boolean canConfirm() {
        return configured() && !accessToken.isEmpty() && !tokenExpired(Instant.now());
    }

    public boolean tokenExpired(Instant now) {
        return tokenExpiresAt().map(now::isAfter).orElse(false);
    }

    /** When the token stops working, read from the token itself (a JWT); empty when it doesn't say. */
    public Optional<Instant> tokenExpiresAt() {
        String[] parts = accessToken.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Matcher m = EXP.matcher(payload);
            return m.find() ? Optional.of(Instant.ofEpochSecond(Long.parseLong(m.group(1)))) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
