package dev.handsonai.agent;

import java.util.function.Function;

/** The settings of chapter 16, read from properties. A missing property takes its default. */
public record ObsSettings(Usage.Rates rates, Health.Thresholds thresholds, int window, int sampleEvery) {

    public static ObsSettings from(Function<String, String> get) {
        return new ObsSettings(
                new Usage.Rates(number(get, "obs.price-in-per-1k", 0.0), number(get, "obs.price-out-per-1k", 0.0)),
                new Health.Thresholds(number(get, "obs.max-bad-rate", 0.10), (long) number(get, "obs.max-p95-ms", 60000),
                        number(get, "obs.max-avg-model-calls", 8), number(get, "obs.max-model-fail-rate", 0.05), (int) number(get, "obs.min-runs", 20)),
                (int) number(get, "obs.window", 50), (int) number(get, "obs.sample-every", 10));
    }

    public static ObsSettings defaults() {
        return from(k -> null);
    }

    private static double number(Function<String, String> get, String key, double fallback) {
        String v = get.apply(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        try {
            return Double.parseDouble(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number, but it is \"" + v + "\"");
        }
    }
}
