package com.samang.pos.pos_system.security;

import com.samang.pos.pos_system.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing: after {@value #MAX_TRIES} wrong passwords for one account, it waits five minutes.
 * Kept in memory, so it is per server and a restart clears it.
 */
@Component
public class LoginThrottle {
    static final int MAX_TRIES = 5;
    static final Duration WAIT = Duration.ofMinutes(5);
    private static final int CLEAN_UP_ABOVE = 10_000;

    private record Tries(int count, Instant until) {
    }

    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    private final InstantSource clock;

    public LoginThrottle() {
        this(InstantSource.system());
    }

    LoginThrottle(InstantSource clock) {
        this.clock = clock;
    }

    /** Call before checking the password. Counts first, so many guesses sent at once can't slip past the limit. */
    public void attempt(String account) {
        Instant now = clock.instant();
        if (tries.size() > CLEAN_UP_ABOVE) {
            tries.values().removeIf(t -> !now.isBefore(t.until()));
        }
        tries.compute(key(account), (k, t) -> {
            if (t == null || !now.isBefore(t.until())) {
                return new Tries(1, now.plus(WAIT));
            }
            if (t.count() >= MAX_TRIES) {
                long minutes = Math.max(1, Duration.between(now, t.until()).plusSeconds(59).toMinutes());
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many wrong passwords. Try again in %d %s.".formatted(minutes, minutes == 1 ? "minute" : "minutes"));
            }
            return new Tries(t.count() + 1, now.plus(WAIT));
        });
    }

    /** Call after the right password. */
    public void succeeded(String account) {
        tries.remove(key(account));
    }

    private static String key(String account) {
        return account.trim().toLowerCase();
    }
}
