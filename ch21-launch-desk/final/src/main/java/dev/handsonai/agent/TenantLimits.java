package dev.handsonai.agent;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The settings of chapter 20: how much may one tenant use?
 *
 * @param ratePerMinute average requests a minute that one tenant may start (default 30)
 * @param burst         how many it may start at once, after being quiet (default 5)
 * @param dailyTokens   tokens a tenant may use in one day, 0 for no limit (default 0)
 * @param overrides     a different daily limit for some tenants, for example {@code acme=200000,globex=50000}
 * @param zone          the time zone that says where a day starts and ends (default UTC)
 */
public record TenantLimits(int ratePerMinute, int burst, long dailyTokens, Map<String, Long> overrides, ZoneId zone) {

    public static TenantLimits from(Function<String, String> get) {
        int rate = (int) whole(get, "tenant.rate-per-minute", 30, 1);
        int burst = (int) whole(get, "tenant.burst", 5, 1);
        long daily = whole(get, "tenant.daily-tokens", 0, 0);
        return new TenantLimits(rate, burst, daily, overrides(get.apply("tenant.daily-tokens-overrides")), zone(get.apply("tenant.zone")));
    }

    public static TenantLimits defaults() {
        return from(k -> null);
    }

    /** The daily limit of one tenant: its own, or the general one. 0 means no limit. */
    public long dailyLimit(String tenant) {
        return overrides.getOrDefault(tenant, dailyTokens);
    }

    private static long whole(Function<String, String> get, String key, long fallback, long lowest) {
        String v = get.apply(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        long n;
        try {
            n = Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number, not \"" + v + "\"");
        }
        if (n < lowest) {
            throw new IllegalArgumentException(key + " must be " + lowest + " or more, not " + n);
        }
        return n;
    }

    private static Map<String, Long> overrides(String text) {
        Map<String, Long> map = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return map;
        }
        for (String part : text.split(",")) {
            String[] kv = part.trim().split("=");
            if (kv.length != 2 || kv[0].isBlank()) {
                throw new IllegalArgumentException("tenant.daily-tokens-overrides must look like acme=200000,globex=50000, not \"" + text + "\"");
            }
            try {
                long n = Long.parseLong(kv[1].trim());
                if (n < 0) {
                    throw new NumberFormatException();
                }
                map.put(kv[0].trim(), n);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("tenant.daily-tokens-overrides: \"" + kv[1].trim() + "\" is not a whole number of tokens");
            }
        }
        return map;
    }

    private static ZoneId zone(String text) {
        if (text == null || text.isBlank()) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(text.trim());
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("tenant.zone must be a time zone like Europe/Oslo or UTC, not \"" + text.trim() + "\"");
        }
    }
}
