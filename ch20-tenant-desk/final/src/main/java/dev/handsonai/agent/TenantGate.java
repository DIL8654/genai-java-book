package dev.handsonai.agent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Asks, before a run starts: may this tenant run now? Two limits, checked in this order.
 * <ol>
 *   <li><b>Daily token budget</b>, from the traces on disk, so it holds across runs and across programs. A tenant that has used
 *       its tokens today is told so. This check takes no token from the bucket.</li>
 *   <li><b>Rate</b>, with one {@link TokenBucket} for each tenant, kept in memory. It stops one tenant from sending a flood
 *       and starving the rest. A bucket lives only as long as the program does.</li>
 * </ol>
 * One tenant's use never changes the verdict of another tenant.
 */
public final class TenantGate {

    /** @param kind "ok", "budget" or "rate" */
    public record Verdict(boolean allowed, String kind, String message) {}

    private final TenantLimits limits;
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public TenantGate(TenantLimits limits) {
        this.limits = limits;
    }

    public Verdict check(String tenant, List<Trace> traces, long nowMillis) {
        long limit = limits.dailyLimit(tenant);
        if (limit > 0) {
            long used = tokensToday(traces, tenant, nowMillis, limits.zone());
            if (used >= limit) {
                return new Verdict(false, "budget",
                        "tenant " + tenant + " has used " + used + " of its " + limit + " tokens today. Try again tomorrow, or ask for a bigger budget.");
            }
        }
        TokenBucket bucket = buckets.computeIfAbsent(tenant, t -> new TokenBucket(limits.burst(), limits.ratePerMinute() / 60.0));
        if (!bucket.tryTake(nowMillis)) {
            long seconds = Math.max(1, (bucket.retryAfterMillis(nowMillis) + 999) / 1000);
            return new Verdict(false, "rate", "tenant " + tenant + " is sending too fast. Try again in " + seconds + " s.");
        }
        return new Verdict(true, "ok", "");
    }

    /** Input and output tokens of the model calls of one tenant, in the day that holds {@code nowMillis}. */
    public static long tokensToday(List<Trace> traces, String tenant, long nowMillis, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate();
        return tokensOn(traces, tenant, day, zone);
    }

    public static long tokensOn(List<Trace> traces, String tenant, LocalDate day, ZoneId zone) {
        long from = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long sum = 0;
        for (Trace t : traces) {
            if (!t.tenant().equals(tenant) || t.startMs() < from || t.startMs() >= to) {
                continue;
            }
            for (Span s : t.spans()) {
                if (s.kind().equals("model")) {
                    sum += s.num("tokens_in") + s.num("tokens_out");
                }
            }
        }
        return sum;
    }
}
