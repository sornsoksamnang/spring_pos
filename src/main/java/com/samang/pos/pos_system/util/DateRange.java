package com.samang.pos.pos_system.util;

import com.samang.pos.pos_system.exception.BadRequestException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A range of whole days, both included. Missing ends default to today. */
public record DateRange(LocalDate from, LocalDate to) {
    private static final int MAX_DAYS = 366;

    public static DateRange of(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate f = from != null ? from : (to != null ? to : today);
        LocalDate t = to != null ? to : (from != null ? from : today);
        if (t.isBefore(f)) {
            throw new BadRequestException("'to' date can not be before 'from' date");
        }
        if (f.plusDays(MAX_DAYS).isBefore(t)) {
            throw new BadRequestException("Date range can not be longer than %d days".formatted(MAX_DAYS));
        }
        return new DateRange(f, t);
    }

    public LocalDateTime start() {
        return from.atStartOfDay();
    }

    /** Exclusive end: the start of the day after 'to'. */
    public LocalDateTime endExclusive() {
        return to.plusDays(1).atStartOfDay();
    }
}
