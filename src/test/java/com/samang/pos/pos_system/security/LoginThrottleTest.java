package com.samang.pos.pos_system.security;

import com.samang.pos.pos_system.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginThrottleTest {
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final LoginThrottle throttle = new LoginThrottle(() -> now);

    private void tries(int times) {
        for (int i = 0; i < times; i++) throttle.attempt("Dara");
    }

    @Test
    void blocksTheSixthTry_whateverTheCase_untilTheWaitIsOver() {
        tries(5);
        assertThatThrownBy(() -> throttle.attempt(" dara")).isInstanceOf(ApiException.class).hasMessageContaining("5 minutes");
        assertThatCode(() -> throttle.attempt("sokha")).doesNotThrowAnyException();
        now = now.plus(Duration.ofMinutes(5));
        assertThatCode(() -> throttle.attempt("dara")).doesNotThrowAnyException();
    }

    @Test
    void theRightPasswordStartsTheCountAgain() {
        tries(4);
        throttle.succeeded("dara");
        assertThatCode(() -> tries(5)).doesNotThrowAnyException();
    }
}
