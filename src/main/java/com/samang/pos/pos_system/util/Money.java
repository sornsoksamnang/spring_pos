package com.samang.pos.pos_system.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Dollar amounts keep cents; riel amounts are rounded to 100, the smallest note in use. */
public final class Money {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    public static BigDecimal usd(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    /** Dollars in riel at the given rate, to the nearest 100 riel; null when there is no rate. */
    public static BigDecimal khr(BigDecimal dollars, BigDecimal rate) {
        if (dollars == null || rate == null || rate.signum() <= 0) {
            return null;
        }
        return dollars.multiply(rate).divide(HUNDRED, 0, RoundingMode.HALF_UP).multiply(HUNDRED);
    }

    /** Riel in dollars, to the cent. */
    public static BigDecimal khrToUsd(BigDecimal riel, BigDecimal rate) {
        return riel.divide(rate, 2, RoundingMode.HALF_UP);
    }
}
