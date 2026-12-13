package dev.handsonai.agent;

import java.util.function.Function;

/**
 * The settings of chapter 19: when is a new version allowed to go out?
 *
 * @param maxRegressions cases that passed before and fail now; more than this is a no-go (default 0)
 * @param minPassRate    the lowest pass rate of the new version, from 0 to 1 (default 0.80)
 * @param maxDrop        the biggest fall of the pass rate against the old version, from 0 to 1 (default 0.05)
 * @param minCases       fewer cases than this prove too little (default 10)
 */
public record ReleaseSettings(int maxRegressions, double minPassRate, double maxDrop, int minCases) {

    public static ReleaseSettings from(Function<String, String> get) {
        int regressions = (int) whole(get, "release.max-regressions", 0, 0);
        double min = fraction(get, "release.min-pass-rate", 0.80);
        double drop = fraction(get, "release.max-drop", 0.05);
        int cases = (int) whole(get, "release.min-cases", 10, 1);
        return new ReleaseSettings(regressions, min, drop, cases);
    }

    public static ReleaseSettings defaults() {
        return from(k -> null);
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

    private static double fraction(Function<String, String> get, String key, double fallback) {
        String v = get.apply(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        double d;
        try {
            d = Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number from 0 to 1, not \"" + v + "\"");
        }
        if (d < 0 || d > 1) {
            throw new IllegalArgumentException(key + " must be a number from 0 to 1, not " + v.trim());
        }
        return d;
    }
}
