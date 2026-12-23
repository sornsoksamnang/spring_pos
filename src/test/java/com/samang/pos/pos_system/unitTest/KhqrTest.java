package com.samang.pos.pos_system.unitTest;

import com.samang.pos.pos_system.util.Khqr;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KhqrTest {
    private static final Instant AT = Instant.ofEpochMilli(1766383200500L);
    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

    private static Khqr.Payload make(String amount, String bill) {
        return Khqr.individual("samnang_pos@aclb", "Samnang Phone Shop", "Phnom Penh",
                new BigDecimal(amount), Khqr.Currency.USD, bill, AT, TEN_MINUTES);
    }

    // The expected strings come from the PHP KhqrGenerator that takes real payments in CEC-Electronic,
    // run with the same inputs and clock, so both produce byte-for-byte the same QR (and so the same MD5).
    @Test
    void matchesTheReferenceGenerator() {
        assertThat(make("12.50", "ORD8KX2PQ").qr()).isEqualTo(
                "00020101021229200016samnang_pos@aclb520459995303840540412.55802KH5918Samnang Phone Shop"
                        + "6010Phnom Penh62130109ORD8KX2PQ993400131766383200500011317663838005006304218D");
        assertThat(make("12.50", "ORD8KX2PQ").md5()).isEqualTo("9a60bb32c9c1ff0180bf37cc1687c4be");

        assertThat(make("0.20", "POS-AB12").qr()).isEqualTo(
                "00020101021229200016samnang_pos@aclb52045999530384054030.25802KH5918Samnang Phone Shop"
                        + "6010Phnom Penh62120108POS-AB1299340013176638320050001131766383800500630423F5");

        assertThat(make("1499.00", null).qr()).isEqualTo(
                "00020101021229200016samnang_pos@aclb520459995303840540414995802KH5918Samnang Phone Shop"
                        + "6010Phnom Penh993400131766383200500011317663838005006304B090");
    }

    @Test
    void expiresAfterItsLifetime() {
        Khqr.Payload qr = make("5", "X");
        assertThat(qr.createdAt()).isEqualTo(AT);
        assertThat(qr.expiresAt()).isEqualTo(AT.plus(TEN_MINUTES));
    }

    @Test
    void cutsLongNamesToTheSpecLimits() {
        Khqr.Payload qr = Khqr.individual("a@b", "A very long shop name that keeps going", "Kampong Speu Province",
                BigDecimal.ONE, Khqr.Currency.USD, "B".repeat(40), AT, TEN_MINUTES);
        assertThat(qr.qr())
                .contains("5925A very long shop name tha6015")
                .contains("6015Kampong Speu Pr")
                .contains("62290125" + "B".repeat(25));
    }

    @Test
    void refusesWhatBakongWouldRefuse() {
        assertThatThrownBy(() -> Khqr.individual("no-bank", "Shop", "PP", BigDecimal.ONE, Khqr.Currency.USD, "", AT, TEN_MINUTES))
                .hasMessageContaining("name@bank");
        assertThatThrownBy(() -> make("0", "X")).hasMessageContaining("more than zero");
    }
}
