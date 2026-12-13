package dev.handsonai.agent;

import java.util.function.Function;

/**
 * The settings of chapter 18.
 *
 * @param cache         true: keep answers and give them again for the same question (default false)
 * @param ttlSeconds    how long an answer may be given again
 * @param maxEntries    the most answers kept; the one used longest ago goes first
 * @param largeModel    the bigger model to use when the small one fails or cuts off; empty: no cascade
 */
public record CostSettings(boolean cache, long ttlSeconds, int maxEntries, String largeModel) {

    public boolean cascade() {
        return !largeModel.isEmpty();
    }

    public static CostSettings from(Function<String, String> get) {
        String mode = text(get, "cost.cache", "off").toLowerCase();
        if (!mode.equals("on") && !mode.equals("off")) {
            throw new IllegalArgumentException("cost.cache must be on or off, not \"" + mode + "\"");
        }
        return new CostSettings(mode.equals("on"), whole(get, "cost.cache-ttl-seconds", 3600), (int) whole(get, "cost.cache-max-entries", 200),
                text(get, "cost.large-model", ""));
    }

    public static CostSettings defaults() {
        return from(k -> null);
    }

    private static String text(Function<String, String> get, String key, String fallback) {
        String v = get.apply(key);
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    private static long whole(Function<String, String> get, String key, long fallback) {
        String v = get.apply(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        try {
            long n = Long.parseLong(v.trim());
            if (n < 1) {
                throw new IllegalArgumentException(key + " must be 1 or more, not " + n);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number, not \"" + v + "\"");
        }
    }
}
