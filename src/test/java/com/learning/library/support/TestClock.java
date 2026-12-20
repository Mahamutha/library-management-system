package com.learning.library.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Mutable UTC clock for deterministic tests. Can be told to fail. */
public final class TestClock extends Clock {
    private Instant now;
    private boolean failing;

    public TestClock(LocalDate date) {
        set(date);
    }

    public void set(LocalDate date) {
        now = date.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public void setFailing(boolean failing) {
        this.failing = failing;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        if (failing) {
            throw new IllegalStateException("clock unavailable");
        }
        return now;
    }
}
