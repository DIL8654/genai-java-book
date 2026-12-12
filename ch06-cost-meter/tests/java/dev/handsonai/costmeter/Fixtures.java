package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Small helpers so each test reads in one line. */
final class Fixtures {

    static final Price SMALL = new Price(new BigDecimal("0.15"), new BigDecimal("0.60"));
    static final Instant NOON = Instant.parse("2026-12-12T12:00:00Z");

    private Fixtures() {}

    static Clock clockAt(Instant at) {
        return Clock.fixed(at, ZoneOffset.UTC);
    }

    static Entry entry(String tenant, Instant at, String cost) {
        return new Entry(at, tenant, "r1", "example-small", 100, 50, new BigDecimal(cost));
    }
}
