package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The commands {@code config-check} and {@code version}. A container that starts with a wrong setting should say so at
 * once and stop, and not fail on the first customer. {@code config-check} loads every group of settings, prints one line for
 * each, and shows the secrets of the environment with their values hidden.
 */
public final class ConfigCheck {

    private ConfigCheck() {}

    /** A value is hidden when its name suggests a secret. A missing value is shown as "(not set)". */
    public static String shown(String name, String value) {
        if (value == null || value.isBlank()) {
            return "(not set)";
        }
        String n = name.toUpperCase();
        boolean secret = n.contains("PASSWORD") || n.contains("KEY") || n.contains("TOKEN") || n.contains("SECRET")
                || value.toLowerCase().contains("password=");
        return secret ? "****" : value;
    }

    /**
     * @param get   reads a setting by its property name (for example {@code guard.mode})
     * @param shown the environment values to list, by name, in the order to print
     */
    public static String render(Function<String, String> get, Map<String, String> shown) {
        StringBuilder sb = new StringBuilder();
        int problems = 0;
        problems += group(sb, "observability", () -> {
            ObsSettings o = ObsSettings.from(get);
            return "window " + o.window() + ", sample every " + o.sampleEvery();
        });
        problems += group(sb, "guard", () -> {
            GuardSettings g = GuardSettings.from(get);
            return "mode " + g.mode() + ", " + g.allowedHosts().size() + " allowed host(s), " + g.tenants().size() + " tenant(s)";
        });
        problems += group(sb, "cost", () -> {
            CostSettings c = CostSettings.from(get);
            return "cache " + (c.cache() ? "on" : "off") + ", cascade " + (c.cascade() ? "to " + c.largeModel() : "off");
        });
        problems += group(sb, "release", () -> {
            ReleaseSettings r = ReleaseSettings.from(get);
            return "max regressions " + r.maxRegressions() + ", min pass rate " + Math.round(r.minPassRate() * 100)
                    + "%, max drop " + Math.round(r.maxDrop() * 100) + " points, min cases " + r.minCases();
        });
        List<String> names = new ArrayList<>(shown.keySet());
        for (String name : names) {
            sb.append(String.format("env   %-22s %s%n", name, shown(name, shown.get(name))).replace("\r", ""));
        }
        sb.append(problems == 0 ? "RESULT: ok\n" : "RESULT: " + problems + " problem(s)\n");
        return sb.toString();
    }

    private static int group(StringBuilder sb, String name, Supplier<String> load) {
        try {
            sb.append(String.format("ok    %-14s %s%n", name, load.get()).replace("\r", ""));
            return 0;
        } catch (IllegalArgumentException e) {
            sb.append(String.format("FAIL  %-14s %s%n", name, e.getMessage()).replace("\r", ""));
            return 1;
        }
    }

    /** The line of the {@code version} command, from the two environment values the build sets. */
    public static String version(String version, String commit) {
        return "ship-desk " + (version == null || version.isBlank() ? "dev" : version.trim())
                + " commit " + (commit == null || commit.isBlank() ? "unknown" : commit.trim()) + "\n";
    }
}
