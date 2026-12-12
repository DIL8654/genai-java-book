package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.time.Instant;

/** One line of the ledger: who spent what, on which model, and when. */
public record Entry(Instant at, String tenant, String requestId, String model,
                    long inputTokens, long outputTokens, BigDecimal cost) {}
