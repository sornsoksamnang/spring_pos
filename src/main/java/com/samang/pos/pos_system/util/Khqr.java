package com.samang.pos.pos_system.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Builds Bakong KHQR strings locally, following the NBC KHQR spec: EMVCo tag-length-value fields
 * ending in a CRC16/CCITT-FALSE checksum. No call to Bakong is needed to make a QR; Bakong is only
 * asked later whether the QR (found by its MD5) has been paid.
 */
public final class Khqr {
    private Khqr() {
    }

    /** USD is the shop's currency; KHR (riel) is here so the format is complete. */
    public enum Currency {
        USD("840", 2), KHR("116", 0);

        final String code;
        final int decimals;

        Currency(String code, int decimals) {
            this.code = code;
            this.decimals = decimals;
        }
    }

    /**
     * @param qr  the text to show as a QR code
     * @param md5 lowercase hex MD5 of {@code qr}: what Bakong's check_transaction_by_md5 is asked about
     */
    public record Payload(String qr, String md5, Instant createdAt, Instant expiresAt) {
    }

    /**
     * A dynamic KHQR for a fixed amount, paid to an individual Bakong account (tag 29).
     *
     * @param accountId    the Bakong account the money goes to, e.g. {@code shop_name@aclb}
     * @param merchantName shown in the paying app; cut to 25 characters
     * @param merchantCity cut to 15 characters
     * @param billNumber   the order or sale reference; cut to 25 characters
     * @param lifetime     the paying app refuses the QR after this
     */
    public static Payload individual(String accountId, String merchantName, String merchantCity,
                                     BigDecimal amount, Currency currency, String billNumber,
                                     Instant createdAt, Duration lifetime) {
        if (accountId == null || !accountId.contains("@")) {
            throw new IllegalArgumentException("A Bakong account id looks like name@bank");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("A KHQR amount must be more than zero");
        }
        if (merchantName == null || merchantName.isBlank()) {
            throw new IllegalArgumentException("A KHQR needs a merchant name");
        }
        Instant expiresAt = createdAt.plus(lifetime);

        StringBuilder qr = new StringBuilder();
        qr.append(field("00", "01"));                                   // payload format indicator
        qr.append(field("01", "12"));                                   // dynamic: the amount can't be changed
        qr.append(field("29", field("00", accountId)));                  // individual account
        qr.append(field("52", "5999"));                                 // merchant category: misc. retail
        qr.append(field("53", currency.code));
        qr.append(field("54", amountText(amount, currency)));
        qr.append(field("58", "KH"));
        qr.append(field("59", cut(merchantName.trim(), 25)));
        qr.append(field("60", cut(merchantCity == null || merchantCity.isBlank() ? "Phnom Penh" : merchantCity.trim(), 15)));
        if (billNumber != null && !billNumber.isBlank()) {
            qr.append(field("62", field("01", cut(billNumber, 25))));
        }
        qr.append(field("99", field("00", String.valueOf(createdAt.toEpochMilli()))
                + field("01", String.valueOf(expiresAt.toEpochMilli()))));
        qr.append("6304");                                              // CRC tag and length; the CRC covers them too
        qr.append(crc16(qr.toString()));

        String text = qr.toString();
        return new Payload(text, md5(text), createdAt, expiresAt);
    }

    /** 10.00 is written "10" and 0.20 "0.2", the way the reference integration does and banking apps accept. */
    static String amountText(BigDecimal amount, Currency currency) {
        BigDecimal rounded = amount.setScale(currency.decimals, RoundingMode.HALF_UP);
        return rounded.signum() == 0 ? "0" : rounded.stripTrailingZeros().toPlainString();
    }

    static String field(String tag, String value) {
        if (value.length() > 99) {
            throw new IllegalArgumentException("KHQR field %s is longer than 99 characters".formatted(tag));
        }
        return tag + "%02d".formatted(value.length()) + value;
    }

    /** CRC16/CCITT-FALSE: polynomial 0x1021, start 0xFFFF, as 4 uppercase hex digits. */
    static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xFFFF : (crc << 1) & 0xFFFF;
            }
        }
        return "%04X".formatted(crc);
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String md5(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 is always available in the JDK", e);
        }
    }
}
